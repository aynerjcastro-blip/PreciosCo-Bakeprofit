"""Scraper de repuestos automotrices -> public.scraped_offers (staging).

Convención de esta revisión: cada cambio respecto a la versión anterior lleva un
comentario "# FIX:" con el motivo y la fuente (DECISIONS.md / Jira).

Alcance (DECISIONS.md, "Repuestos en el procesador"): este script solo escribe datos
crudos. La referencia del fabricante viaja en store_sku (normalizada) y en reason
(cruda + fuente). El procesador la ignora hasta el Sprint 3: toda oferta de repuestos
queda UNCLASSIFIED ("identidad por referencia pendiente (Sprint 3)").
"""
import argparse
import json
import os
import re
import sys
import time
import unicodedata
import uuid
from datetime import datetime, timezone
from email.utils import parsedate_to_datetime
from urllib.parse import quote, quote_plus, urljoin, urlparse

import requests
from bs4 import BeautifulSoup

try:
    import psycopg
except ImportError:
    psycopg = None

try:
    import psycopg2
except ImportError:
    psycopg2 = None

STORE_MAP = {
    16: {"nombre": "zona repuestera", "base": "https://zonarepuestera.com.co"},
    17: {"nombre": "autoplanet", "base": "https://www.autoplanet.com.co"},
    18: {"nombre": "importadora", "base": "https://www.importadorasasociadas.com"},
}

# FIX: el id 55 estaba incrustado en el SQL. Se mantiene el valor (no verificable con los
# adjuntos: ver informe) pero queda en una constante para poder corregirlo en un solo sitio.
CATEGORY_ID_REPUESTOS = 55

# ---------------------------------------------------------------------------
# Identificación, ritmo y reintentos
# ---------------------------------------------------------------------------
# FIX: el User-Agent simulaba Chrome. DECISIONS ("Scraper con la API VTEX" y "No se esquiva
# la verificación con ... cabeceras de navegador") exige un UA que identifique al proyecto.
UA_TOKEN = "PreciosCo-Scraper"


def construir_user_agent() -> str:
    ua = os.getenv("SCRAPER_USER_AGENT")
    if ua:
        return ua
    # El contacto real del proyecto es un pendiente de DECISIONS (SCRUM-168, pendiente 2):
    # se inyecta por entorno; no se inventa uno.
    contacto = os.getenv("SCRAPER_CONTACT", "contacto-pendiente")
    return f"{UA_TOKEN}/1.0 (comparador de precios PreciosCo; {contacto})"


HEADERS = {
    "User-Agent": construir_user_agent(),
    "Accept-Language": "es-CO,es;q=0.9,en;q=0.8",
}

# FIX: DECISIONS ("robots.txt y ritmo"): pausa por defecto de 5 s entre páginas HTML y
# Crawl-delay de robots.txt si lo declara. Para API VTEX/REST DECISIONS solo pide "pausas";
# 1,5 s es el mínimo que fija para Cutis (valor propio, configurable hacia arriba).
PAUSA_HTML_S = max(5.0, float(os.getenv("PAUSA_HTML_S", "5")))
PAUSA_API_S = max(1.5, float(os.getenv("PAUSA_API_S", "1.5")))
MAX_REINTENTOS = int(os.getenv("MAX_REINTENTOS", "3"))
MAX_RETRY_AFTER_S = float(os.getenv("MAX_RETRY_AFTER_S", "120"))
# FIX: un Crawl-delay enorme (p. ej. 3600 s, caso La Economía, hallazgo 13) no se acata
# durmiendo horas ni se ignora: la tienda se omite con error visible.
MAX_CRAWL_DELAY_S = float(os.getenv("MAX_CRAWL_DELAY_S", "60"))
TIMEOUT_S = 15


class ScrapeError(Exception):
    """Fallo de un target (red, HTTP, robots, formato). El target se omite, la corrida sigue."""


class Bloqueado(ScrapeError):
    """La tienda nos bloquea o prohíbe la ruta. No se insiste ni se evade (DECISIONS)."""


def _patron_a_regex(patron: str) -> re.Pattern:
    anclado = patron.endswith("$")
    if anclado:
        patron = patron[:-1]
    cuerpo = ".*".join(re.escape(p) for p in patron.split("*"))
    return re.compile("^" + cuerpo + ("$" if anclado else ""))


class ReglasRobots:
    """Analizador mínimo de robots.txt con soporte de `*` y `$` en rutas y Crawl-delay."""

    def __init__(self, reglas=None, crawl_delay=None):
        self.reglas = [(a, p, _patron_a_regex(p)) for a, p in (reglas or []) if p]
        self.crawl_delay = crawl_delay

    @classmethod
    def desde_texto(cls, texto: str) -> "ReglasRobots":
        grupos, agentes, reglas, delay, en_reglas = [], [], [], None, False
        for linea in texto.splitlines():
            linea = linea.split("#", 1)[0].strip()
            if ":" not in linea:
                continue
            campo, valor = (x.strip() for x in linea.split(":", 1))
            campo = campo.lower()
            if campo == "user-agent":
                if en_reglas:
                    grupos.append((agentes, reglas, delay))
                    agentes, reglas, delay, en_reglas = [], [], None, False
                agentes.append(valor.lower())
            elif campo in ("allow", "disallow"):
                en_reglas = True
                reglas.append((campo == "allow", valor))
            elif campo == "crawl-delay":
                en_reglas = True
                try:
                    delay = float(valor)
                except ValueError:
                    pass
        if agentes:
            grupos.append((agentes, reglas, delay))
        token = UA_TOKEN.lower()
        elegidos = [g for g in grupos if any(a != "*" and a in token for a in g[0])] or [
            g for g in grupos if "*" in g[0]
        ]
        todas, delay_final = [], None
        for _, rg, d in elegidos:
            todas += rg
            if d is not None:
                delay_final = d if delay_final is None else max(delay_final, d)
        return cls(todas, delay_final)

    def permitido(self, url: str) -> bool:
        p = urlparse(url)
        ruta = (p.path or "/") + (f"?{p.query}" if p.query else "")
        mejor_len, mejor_allow = -1, True
        for allow, patron, rx in self.reglas:
            if rx.match(ruta):
                if len(patron) > mejor_len or (len(patron) == mejor_len and allow):
                    mejor_len, mejor_allow = len(patron), allow
        return mejor_allow


class ClienteHTTP:
    """FIX: cliente único con robots.txt por tienda, pausa/Crawl-delay, Retry-After y
    reintentos acotados. Antes cada scraper llamaba a requests.get sin ninguno de los cuatro."""

    def __init__(self):
        self.sesion = requests.Session()
        self.sesion.headers.update(HEADERS)
        self._robots: dict[str, object] = {}
        self._ultimo: dict[str, float] = {}
        self._bloqueadas: set[str] = set()

    @staticmethod
    def _origen(url: str) -> str:
        p = urlparse(url)
        return f"{p.scheme}://{p.netloc}"

    def esta_bloqueada(self, base: str) -> bool:
        return self._origen(base) in self._bloqueadas

    def _reglas(self, origen: str) -> ReglasRobots:
        if origen not in self._robots:
            try:
                r = self.sesion.get(f"{origen}/robots.txt", timeout=TIMEOUT_S)
                if r.status_code == 200:
                    self._robots[origen] = ReglasRobots.desde_texto(r.text)
                elif r.status_code in (404, 410):
                    self._robots[origen] = ReglasRobots()  # sin robots.txt: sin restricciones
                elif r.status_code in (401, 403):
                    self._robots[origen] = Bloqueado(f"robots.txt de {origen} responde {r.status_code}")
                else:
                    self._robots[origen] = ScrapeError(f"robots.txt de {origen} no disponible (HTTP {r.status_code})")
            except requests.RequestException as e:
                self._robots[origen] = ScrapeError(f"robots.txt de {origen} inaccesible: {e}")
            self._ultimo[origen] = time.monotonic()
            reg = self._robots[origen]
            if isinstance(reg, ReglasRobots):
                print(f"  [robots] {origen}: {len(reg.reglas)} reglas, crawl-delay={reg.crawl_delay}")
        reg = self._robots[origen]
        if isinstance(reg, Bloqueado):
            self._bloqueadas.add(origen)
        if isinstance(reg, Exception):
            # Sin poder leer robots.txt no se scrapea (no se asume permiso).
            raise reg
        return reg

    def _esperar(self, origen: str, pausa: float, reglas: ReglasRobots) -> None:
        delay = max(pausa, reglas.crawl_delay or 0.0)
        ultimo = self._ultimo.get(origen)
        if ultimo is not None:
            falta = delay - (time.monotonic() - ultimo)
            if falta > 0:
                time.sleep(falta)

    @staticmethod
    def _retry_after(r: requests.Response) -> float | None:
        v = r.headers.get("Retry-After")
        if not v:
            return None
        v = v.strip()
        if v.isdigit():
            return float(v)
        try:
            dt = parsedate_to_datetime(v)
            return max(0.0, (dt - datetime.now(timezone.utc)).total_seconds())
        except (TypeError, ValueError):
            return None

    def get(self, url: str, tipo: str = "html", headers: dict | None = None) -> requests.Response:
        origen = self._origen(url)
        if origen in self._bloqueadas:
            raise Bloqueado(f"{origen} bloqueada en esta corrida")
        reglas = self._reglas(origen)
        if reglas.crawl_delay and reglas.crawl_delay > MAX_CRAWL_DELAY_S:
            raise ScrapeError(
                f"{origen} declara Crawl-delay={reglas.crawl_delay}s (> {MAX_CRAWL_DELAY_S}s): tienda omitida"
            )
        if not reglas.permitido(url):
            raise ScrapeError(f"robots.txt de {origen} prohíbe {url}")
        pausa = PAUSA_API_S if tipo == "api" else PAUSA_HTML_S
        for intento in range(MAX_REINTENTOS + 1):
            self._esperar(origen, pausa, reglas)
            try:
                r = self.sesion.get(url, headers=headers, timeout=TIMEOUT_S)
            except requests.RequestException as e:
                self._ultimo[origen] = time.monotonic()
                if intento == MAX_REINTENTOS:
                    raise ScrapeError(f"red: {e}") from e
                time.sleep(min(2 ** intento * 2, 30))
                continue
            self._ultimo[origen] = time.monotonic()
            if r.status_code in (401, 403):
                # Bloqueo: no se reintenta ni se evade con proxies/cabeceras/automatización.
                self._bloqueadas.add(origen)
                raise Bloqueado(f"HTTP {r.status_code} en {url}")
            if r.status_code in (429, 500, 502, 503, 504):
                if intento == MAX_REINTENTOS:
                    if r.status_code == 429:
                        self._bloqueadas.add(origen)
                        raise Bloqueado(f"HTTP 429 persistente en {url}")
                    raise ScrapeError(f"HTTP {r.status_code} tras {MAX_REINTENTOS} reintentos en {url}")
                espera = self._retry_after(r)
                if espera is None:
                    espera = min(2 ** intento * 5, 60)
                if espera > MAX_RETRY_AFTER_S:
                    self._bloqueadas.add(origen)
                    raise Bloqueado(f"Retry-After={espera:.0f}s excede el máximo ({MAX_RETRY_AFTER_S:.0f}s)")
                time.sleep(espera)
                continue
            return r
        raise ScrapeError(f"sin respuesta de {url}")  # inalcanzable; defensivo


# ---------------------------------------------------------------------------
# Catálogos de marcas / ruido
# ---------------------------------------------------------------------------
MARCAS_CONOCIDAS = (
    "COEXITO", "WILLARD", "DUNCAN", "MAC", "BOSCH", "HANKOOK", "HELLA",
    "ALPHALINE", "HYUNDAI", "ACDELCO", "ACDEL", "MANDO", "KIXX", "MAZDA",
    "VOLKSWAGEN", "RENAULT", "CHEVROLET", "TOYOTA", "KIA", "NISSAN", "FORD",
    "MONROE", "KYB", "NGK", "DENSO", "FRAM", "MANN", "BREMBO", "TRW", "VALEO",
    "LUK", "SACHS", "MOBIL", "CASTROL", "SHELL", "MOTORCRAFT", "DELCO",
    "BEX-USA", "BEXUSA", "BEX USA", "SPIRAX", "SEVEN", "DGP", "MOBIS",
    "PCY", "MKF", "PYC",
    "SIMONIZ", "QOOL", "KAITEN",
    "YOKOMITSU", "GAP", "YULIM", "JASANPARTS", "WURTEX", "YEHON", "GTI", "SUPI",
    "ONNURI", "APC", "DRAPA", "KTC", "DONGIL",
    "GMSGS", "GM", "FP", "DAC", "TCIC", "APK", "AUTOTOP", "PARTS MALL", "H&Q", "PC",
)

# FIX: marcas de vehículo. En un título "AMORTIGUADOR KYB CHEVROLET AVEO" la versión anterior
# devolvía CHEVROLET (primera de la tupla) en vez de KYB, creando una pareja marca+referencia falsa.
MARCAS_VEHICULO = {
    "HYUNDAI", "MAZDA", "VOLKSWAGEN", "RENAULT", "CHEVROLET", "TOYOTA", "KIA", "NISSAN", "FORD",
}

MODELOS_VEHICULO = {
    "L200", "I10", "I25", "I35", "IX35", "TUCSON", "AVEO", "OPTRA",
    "ONIX", "SANDERO", "DUSTER", "SPARKGT", "COBALT", "CORSA", "JOY", "SAIL",
    "ECOSPORT", "FORESTER", "MONTACARGAS", "CAPTIVA", "TIGGO", "MONTERO",
    "HILUX", "CERATO", "SPECTRA", "MAZDA3", "TRACKER", "FIESTA", "GOL",
    "CARNIVAL", "SOUL", "FORTE", "ATOS",
}

RUIDO_TITULO_ZR = (
    "LIBRE MANTENIMIENTO", "LIBRE MANTE", "SELLADA", "BORNE RH", "BORNE LH",
    "CON PESTAÑA", "SIN PESTAÑA", "CAMIONETAS", "CAMIONETA", "LOC", "IZQ", "DER",
)


# ---------------------------------------------------------------------------
# Normalización
# ---------------------------------------------------------------------------
def sin_tildes(texto: str | None) -> str:
    if not texto:
        return ""
    return "".join(
        c for c in unicodedata.normalize("NFD", texto)
        if unicodedata.category(c) != "Mn"
    )


def normalizar_identidad(val: str | None) -> str:
    if not val:
        return ""
    return re.sub(r"[^A-Z0-9]", "", sin_tildes(val).upper())


def normalizar_marca(val: str | None) -> str:
    # FIX: la marca puede llegar como lista/dict/número desde JSON-LD; antes eso lanzaba
    # TypeError en unicodedata.normalize y tumbaba la corrida entera. Se fuerza a texto.
    norm = normalizar_identidad(texto(val))
    if norm == "ACDEL":
        return "ACDELCO"
    if norm == "BEXUSA":
        return "BEX-USA"
    return norm


def normalizar_referencia(val: str | None) -> str:
    """Referencia del fabricante: solo A-Z0-9 en mayúsculas (RN-32 / ADR-01 en DECISIONS).

    FIX: DECISIONS dice que "la Ñ y las tildes se eliminan". sin_tildes() convertía Ñ en N
    (la dejaba en la referencia). Aquí la Ñ se elimina. NO VERIFICABLE con los adjuntos:
    debe coincidir con ManufacturerReference.normalize() y la columna manufacturer_ref_norm.
    """
    t = texto(val)
    if not t:
        return ""
    t = unicodedata.normalize("NFC", t).upper().replace("Ñ", "")
    return re.sub(r"[^A-Z0-9]", "", sin_tildes(t))


def texto(val) -> str | None:
    """FIX: coerción segura a str (sku/mpn numéricos reventaban en .strip() y el producto se
    descartaba en silencio dentro de un `except: continue`)."""
    if val is None or isinstance(val, bool):
        return None
    if isinstance(val, str):
        s = val.strip()
        return s or None
    if isinstance(val, (int, float)):
        return str(int(val)) if float(val).is_integer() else str(val)
    if isinstance(val, dict):
        return texto(val.get("name") or val.get("@value") or val.get("value"))
    if isinstance(val, list):
        for v in val:
            t = texto(v)
            if t:
                return t
    return None


def limpiar_sufijos_ref(val: str | None) -> str:
    t = texto(val)
    if not t:
        return ""
    return re.sub(r"[+=]+$", "", t).strip()


def limpiar_precio(val) -> float | None:
    """FIX: "49.900,00" daba 4.990.000 y "49.900" daba 49,9 (el primer regex trataba el punto
    como decimal). Ahora se resuelve el separador decimal por posición/longitud."""
    if val is None or isinstance(val, bool):
        return None
    if isinstance(val, (int, float)):
        v = float(val)
        return round(v, 2) if v > 0 else None
    num = re.sub(r"[^\d.,]", "", str(val))
    num = re.sub(r"^[.,]+|[.,]+$", "", num)
    if not re.search(r"\d", num):
        return None
    if "." in num and "," in num:
        if num.rfind(",") > num.rfind("."):
            num = num.replace(".", "").replace(",", ".")
        else:
            num = num.replace(",", "")
    elif "," in num:
        num = num.replace(",", ".") if re.fullmatch(r"\d+,\d{1,2}", num) else num.replace(",", "")
    elif "." in num:
        if num.count(".") > 1 or re.fullmatch(r"\d{1,3}\.\d{3}", num):
            num = num.replace(".", "")  # separador de miles (COP no usa centavos)
    try:
        v = float(num)
    except ValueError:
        return None
    return round(v, 2) if v > 0 else None


# ---------------------------------------------------------------------------
# JSON-LD
# ---------------------------------------------------------------------------
def _nodos_jsonld(data):
    if isinstance(data, list):
        for d in data:
            yield from _nodos_jsonld(d)
    elif isinstance(data, dict):
        if "@graph" in data:
            yield from _nodos_jsonld(data["@graph"])
        yield data


def _es_product(n: dict) -> bool:
    t = n.get("@type")
    return "Product" in t if isinstance(t, list) else t == "Product"


def _imagen_jsonld(img):
    if isinstance(img, str):
        return img.strip() or None
    if isinstance(img, dict):
        return texto(img.get("url") or img.get("contentUrl"))
    if isinstance(img, list):
        for i in img:
            r = _imagen_jsonld(i)
            if r:
                return r
    return None


def extraer_json_ld(soup: BeautifulSoup) -> dict:
    """FIX: maneja @type como lista, @graph anidado, brand string/dict/lista, offers dict/lista/
    vacío/None, image string/dict/lista/vacía y sku/mpn numéricos. Se usa get_text() porque
    script.string es None cuando el nodo tiene varios hijos."""
    for s in soup.find_all("script", type="application/ld+json"):
        raw = s.get_text()
        if not raw or not raw.strip():
            continue
        try:
            data = json.loads(raw)
        except (ValueError, TypeError):
            continue
        for n in _nodos_jsonld(data):
            if not _es_product(n):
                continue
            offers = n.get("offers")
            if isinstance(offers, dict):
                offers = [offers]
            elif not isinstance(offers, list):
                offers = []
            price = None
            for o in offers:
                if isinstance(o, dict) and limpiar_precio(o.get("price")) is not None:
                    price = o.get("price")
                    break
            return {
                "name": texto(n.get("name")),
                "brand": texto(n.get("brand")),
                "sku": texto(n.get("sku")),
                "mpn": texto(n.get("mpn")),
                "price": price,
                "image": _imagen_jsonld(n.get("image")),
            }
    return {}


# ---------------------------------------------------------------------------
# Zona Repuestera (heurística marca/referencia sobre el título)
# ---------------------------------------------------------------------------
def _marca_desde_titulo(up: str) -> str | None:
    """FIX: se elige la marca que aparece primero en el título, priorizando marcas de repuesto
    sobre marcas de vehículo (antes mandaba el orden de la tupla)."""
    candidatos = []
    for m in MARCAS_CONOCIDAS:
        m_limpia = re.sub(r"\s+", " ", sin_tildes(m).upper()).strip()
        mt = re.search(rf"(?<![A-Z0-9]){re.escape(m_limpia)}(?![A-Z0-9])", up)
        if mt:
            if m_limpia == "ACDEL":
                m_limpia = "ACDELCO"
            elif m_limpia in ("BEXUSA", "BEX USA"):
                m_limpia = "BEX-USA"
            candidatos.append((m_limpia in MARCAS_VEHICULO, mt.start(), m_limpia))
    return min(candidatos)[2] if candidatos else None


def parsear_heuristica_zr(titulo: str, codigo_interno: str | None) -> tuple[str | None, str | None, str]:
    up = re.sub(r"\s+", " ", sin_tildes(titulo or "").upper()).strip()
    marca = _marca_desde_titulo(up)

    limpio = up
    for ruido in RUIDO_TITULO_ZR:
        limpio = re.sub(rf"\b{re.escape(sin_tildes(ruido).upper())}\b", " ", limpio)

    refs_paren = re.findall(r"\(([A-Z0-9\-/]{3,25})\)", limpio)
    candidatas_paren = [
        r for r in refs_paren
        if not re.match(r"^\d{1,2}-\d{1,2}$", r)
        and "CM" not in r
        and "MM" not in r
        and normalizar_identidad(r) not in MODELOS_VEHICULO
    ]
    ref_candidata = next((r for r in candidatas_paren if re.search(r"\d", r)), None) or next(
        iter(candidatas_paren), None
    )

    if not ref_candidata:
        for tok in re.findall(r"\b([A-Z]{1,4}\d{2,5}[A-Z0-9\-]*|\d{3,6}[A-Z]{1,3})\b", limpio):
            if normalizar_identidad(tok) not in MODELOS_VEHICULO:
                ref_candidata = tok
                break

    if ref_candidata:
        return marca, ref_candidata, "OEM_OR_MFG"

    cod = texto(codigo_interno)
    if cod:
        return marca, cod, "STORE_INTERNAL"

    return marca, None, "NONE"


# ---------------------------------------------------------------------------
# Tiendas
# ---------------------------------------------------------------------------
def _json_o_error(r: requests.Response, url: str):
    try:
        return r.json()
    except ValueError as e:
        raise ScrapeError(f"respuesta no JSON en {url}") from e


def scrape_importadora(cliente: ClienteHTTP, consulta: str, limite: int = 15) -> list[dict]:
    base = STORE_MAP[18]["base"]
    # FIX: VTEX admite como máximo 50 ítems por petición; se acota para no recibir un 400.
    limite = max(1, min(limite, 50))
    api_url = (
        f"{base}/api/catalog_system/pub/products/search/"
        f"?ft={quote_plus(sin_tildes(consulta))}&_from=0&_to={limite - 1}"
    )
    r = cliente.get(api_url, "api")
    # FIX: antes un 403/429/5xx devolvía [] y el fallo pasaba como "sin resultados". Ahora se
    # eleva para que el target cuente como fallido (alerta de cero resultados).
    if r.status_code not in (200, 206):
        raise ScrapeError(f"HTTP {r.status_code} en {api_url}")
    productos = _json_o_error(r, api_url)
    if not isinstance(productos, list):
        raise ScrapeError(f"formato inesperado en {api_url}")
    out = []
    for p in productos[:limite]:
        if not isinstance(p, dict):
            continue
        items = p.get("items") or []
        sku0 = items[0] if items and isinstance(items[0], dict) else {}
        ref_list = sku0.get("referenceId")
        ref_id = None
        if isinstance(ref_list, list) and ref_list and isinstance(ref_list[0], dict):
            ref_id = texto(ref_list[0].get("Value"))
        ref_prod = limpiar_sufijos_ref(p.get("productReference"))
        # FIX: en Importadora la referencia NO es confiable como del fabricante. En la corrida
        # del 13bfde97 la mayoría de `productReference` son códigos propios de la tienda
        # (modelo-tamaño-sufijo de marca, p. ej. 35-65-780-HEL, o códigos de kit) y las pocas
        # OEM traen un sufijo propio (B6Y1-14-302A-MKT). Se etiqueta STORE_INTERNAL para no
        # contaminar la identidad por referencia del Sprint 3. Evidencia: muestra de 20 filas
        # (no es un porcentaje fiable). Si el equipo decide separar el sufijo, es una regla
        # nueva que debe quedar en DECISIONS.
        ref_raw = limpiar_sufijos_ref(p.get("productReference")) or limpiar_sufijos_ref(ref_id)
        ref_src = "STORE_INTERNAL" if ref_raw else "NONE"
        sellers = sku0.get("sellers") or []
        comm = sellers[0].get("commertialOffer") if sellers and isinstance(sellers[0], dict) else {}
        comm = comm if isinstance(comm, dict) else {}
        price = limpiar_precio(comm.get("Price"))
        list_price = limpiar_precio(comm.get("ListPrice"))
        qty = comm.get("AvailableQuantity")
        disponible = (qty > 0) if isinstance(qty, (int, float)) and not isinstance(qty, bool) else None
        imgs = sku0.get("images") or []
        img = imgs[0].get("imageUrl") if imgs and isinstance(imgs[0], dict) else None
        link_text = texto(p.get("linkText"))
        url = p.get("link") or (urljoin(base, f"/{link_text}/p") if link_text else None)
        out.append({
            "name": (texto(p.get("productName")) or ""),
            "brand_raw": texto(p.get("brand")),
            "brand_src": "PUBLISHED",
            "ref_raw": ref_raw,
            "ref_source": ref_src,
            "price": price,
            "list_price": list_price,
            "product_url": url,
            "image_url": img,
            "disponible": disponible,
        })
    return out


def extraer_ref_autoplanet_ficha(sp: BeautifulSoup, titulo: str) -> str | None:
    # FIX: se quitan relacionados/cabecera/pie antes de leer el texto; antes se buscaba la
    # referencia en TODA la página y podía tomarse la de un producto relacionado.
    for basura in sp.select("header, nav, footer, .related, .upsells, .up-sells, .widget"):
        basura.decompose()
    texto_ficha = sp.get_text("\n")
    m_etiqueta = re.search(
        r"(?<![A-Z0-9ÁÉÍÓÚÑ])(?:REF(?:ERENCIA)?|COD(?:IGO)?|MPN|OEM|PART(?:E)?\s*(?:NO|N°|#)?)\s*[:#]\s*([A-Z0-9\-/\.]{3,25})",
        sin_tildes(texto_ficha).upper(),
    )
    if m_etiqueta:
        cand = limpiar_sufijos_ref(m_etiqueta.group(1))
        if cand and normalizar_identidad(cand) not in MODELOS_VEHICULO:
            return cand

    for fuente in (titulo, texto_ficha):
        if not fuente:
            continue
        up = sin_tildes(fuente).upper()
        m_ref = re.search(
            r"\b(?:AMS\s*\d{3}\.\d{3}|W\d{3,4}/\d{1,3}|OC\d{2,4}|HU\d{2,5}/\d{1,2}|GDB\d{3,5}|D\d{3,4}[A-Z]?|[A-Z]{1,4}\d{2,5}[A-Z0-9\-]*)\b",
            up,
        )
        if m_ref:
            cand = limpiar_sufijos_ref(re.sub(r"\s+", " ", m_ref.group(0)))
            if cand and normalizar_identidad(cand) not in MODELOS_VEHICULO:
                return cand

    return None


def scrape_autoplanet(cliente: ClienteHTTP, consulta: str, limite: int = 8) -> list[dict]:
    base = STORE_MAP[17]["base"]
    search_url = f"{base}/?s={quote_plus(sin_tildes(consulta))}&post_type=product"
    # FIX: cada petición HTML pasa por el cliente (robots + pausa >= 5 s + reintentos). Antes
    # se hacían hasta 9 peticiones seguidas sin pausa alguna.
    r = cliente.get(search_url, "html")
    if r.status_code != 200:
        raise ScrapeError(f"HTTP {r.status_code} en {search_url}")
    soup = BeautifulSoup(r.text, "html.parser")
    for basura in soup.select("header, nav, footer, .mega-menu, .widget"):
        basura.decompose()

    urls = []
    for a in soup.select("main a[href], #main a[href], .products a[href]"):
        href = urljoin(base, a.get("href", ""))
        path = urlparse(href).path.strip("/")
        if (
            href.startswith(base)
            and href not in urls
            and path
            and "/" not in path
            and len(path.split("-")) >= 3
            and not any(x in path for x in ["categoria", "tienda", "carrito", "mi-cuenta", "como-se-cual"])
        ):
            urls.append(href)
            if len(urls) >= limite:
                break

    out = []
    for u in urls:
        try:
            rp = cliente.get(u, "html")
            if rp.status_code != 200:
                raise ScrapeError(f"HTTP {rp.status_code}")
            sp = BeautifulSoup(rp.text, "html.parser")
            jld = extraer_json_ld(sp)
            h1 = sp.find("h1")
            titulo = jld.get("name") or (h1.get_text(" ", strip=True) if h1 else "")
            marca = jld.get("brand")
            brand_src = "PUBLISHED" if marca else "NONE"
            if not marca:
                m_marca = re.search(
                    r"(?<![A-Z0-9ÁÉÍÓÚÑ])MARCA\s*[:#]\s*([A-Z0-9ÁÉÍÓÚÑ\-\s]{2,30})",
                    sp.get_text("\n"),
                    re.I,
                )
                if m_marca:
                    marca = m_marca.group(1).strip().splitlines()[0].strip()
                    brand_src = "PUBLISHED"

            # Prioridad (se conserva): mpn/sku de JSON-LD > selector de SKU > ficha/título.
            # FIX: la fuente se etiqueta con honestidad. mpn = referencia del fabricante;
            # sku (JSON-LD o selector WooCommerce) = código interno de la tienda.
            ref_raw, ref_src = None, "NONE"
            if jld.get("mpn"):
                ref_raw, ref_src = jld["mpn"], "OEM_OR_MFG"
            elif jld.get("sku"):
                ref_raw, ref_src = jld["sku"], "STORE_INTERNAL"
            else:
                sku_el = sp.select_one(".sku, [itemprop='sku'], .product_meta .sku")
                if sku_el and sku_el.get_text(strip=True):
                    ref_raw, ref_src = sku_el.get_text(strip=True), "STORE_INTERNAL"
            if not ref_raw:
                ref_raw = extraer_ref_autoplanet_ficha(sp, titulo)
                ref_src = "OEM_OR_MFG" if ref_raw else "NONE"

            ref_limpia = limpiar_sufijos_ref(ref_raw)
            price = limpiar_precio(jld.get("price"))
            if price is None:
                p_el = sp.select_one("p.price ins .amount, p.price > .amount, .woocommerce-Price-amount")
                if p_el:
                    price = limpiar_precio(p_el.get_text(" ", strip=True))

            out.append({
                "name": (titulo or "").strip(),
                "brand_raw": marca,
                "brand_src": brand_src,
                "ref_raw": ref_limpia,
                "ref_source": ref_src if ref_limpia else "NONE",
                "price": price,
                "list_price": price,
                "product_url": u,
                "image_url": jld.get("image"),
                "disponible": None,
            })
        except Bloqueado:
            raise
        except Exception as e:
            # FIX: antes `except Exception: continue` descartaba la ficha sin dejar rastro
            # (viola SCRUM-243: "no se descarta en silencio").
            print(f"    [WARN] ficha omitida {u}: {e}")
    return out


def scrape_zona_repuestera(cliente: ClienteHTTP, consulta: str, limite: int = 15) -> list[dict]:
    base = STORE_MAP[16]["base"]
    q = quote(sin_tildes(consulta), safe="")
    api_url = f"{base}/api/v1/products/products/?start=1&search={q}&ordering=description"
    # FIX: se quitó la cabecera Referer que imitaba la navegación del sitio ("cabeceras de
    # navegador", DECISIONS). Se conserva solo Accept.
    headers_zr = {"Accept": "application/json, text/plain, */*"}
    r = cliente.get(api_url, "api", headers=headers_zr)
    if r.status_code != 200:
        raise ScrapeError(f"HTTP {r.status_code} en {api_url}")
    data = _json_o_error(r, api_url)
    if isinstance(data, dict):
        raw_items = data.get("results") or data.get("products") or data.get("data") or []
    elif isinstance(data, list):
        raw_items = data
    else:
        raw_items = []

    out = []
    for p in raw_items[:limite]:
        if not isinstance(p, dict):
            continue
        titulo = texto(p.get("name") or p.get("title")) or ""
        marca_heur, ref_heur, ref_src = parsear_heuristica_zr(titulo, p.get("code"))

        raw_price = (
            p.get("discounted_price")
            or p.get("base_price")
            or p.get("price")
            or p.get("sale_price")
            or p.get("precio")
        )
        price = limpiar_precio(raw_price)
        list_price = limpiar_precio(p.get("base_price") or p.get("list_price") or p.get("regular_price"))
        prod_id = p.get("id")

        out.append({
            "name": titulo,
            "brand_raw": marca_heur,
            # La marca de Zona Repuestera se infiere del título (la API no la publica por
            # separado según el gate); se deja constancia en reason.
            "brand_src": "TITLE_HEURISTIC" if marca_heur else "NONE",
            "ref_raw": limpiar_sufijos_ref(ref_heur),
            "ref_source": ref_src,
            "price": price,
            "list_price": list_price,
            "product_url": f"{base}/products/{prod_id}/" if prod_id else f"{base}/products/?search={q}",
            "image_url": texto(p.get("photo_url") or p.get("image") or p.get("image_url")),
            "disponible": None,
        })
    return out


# ---------------------------------------------------------------------------
# Construcción de filas de staging y deduplicación
# ---------------------------------------------------------------------------
def construir_reason(ref_raw: str | None, ref_src: str, brand_src: str, notas: list[str]) -> str:
    # El prefijo "ref_raw=...|src=..." se conserva tal cual (contrato con el Sprint 3).
    partes = [f"ref_raw={(ref_raw or '')[:100]}", f"src={ref_src}", f"brand_src={brand_src}"]
    if notas:
        partes.append("notas=" + ",".join(notas))
    return "|".join(partes)


def marcas_de_tienda(store_id: int) -> set[str]:
    """FIX: nombres que identifican a la propia tienda y no son una marca de repuesto
    (en Importadora, 4 kits de aceite llegaron con brand=IMPORTADORASASOCIADAS)."""
    info = STORE_MAP.get(store_id, {})
    host = urlparse(info.get("base", "")).netloc.lower()
    host = host[4:] if host.startswith("www.") else host
    nombres = {normalizar_identidad(info.get("nombre")), normalizar_identidad(host.split(".")[0])}
    return {n for n in nombres if n}


def preparar_ofertas(items: list[dict], target: dict, run_id: str, ahora: datetime, stats: dict) -> list[dict]:
    filas = []
    for it in items:
        nombre = (it.get("name") or "").strip()
        price = it.get("price")
        # FIX: se descartan en crudo las ofertas sin nombre o sin precio (antes solo las
        # eliminaba la deduplicación) y se cuentan para que no sea silencioso.
        if not nombre or price is None:
            stats["sin_nombre_o_precio"] += 1
            continue
        # FIX: hallazgo 5 de DECISIONS: un producto sin stock no se registra como precio vigente.
        if it.get("disponible") is False:
            stats["sin_stock"] += 1
            continue
        # FIX: list_price coherente: >= price, o = price si la tienda no publica lista.
        lp = it.get("list_price")
        list_price = max(lp, price) if lp else price

        notas: list[str] = []
        marca_norm = normalizar_marca(it.get("brand_raw")) or None
        if marca_norm and marca_norm in marcas_de_tienda(target["store_id"]):
            # FIX: la "marca" es el nombre de la tienda: se trata como ausente (SCRUM-243:
            # sin marca real la oferta no se descarta, queda con su motivo).
            marca_norm = None
            notas.append("MARCA_ES_TIENDA")
        if marca_norm and len(marca_norm) > 100:
            # FIX: truncar la marca fabricaba otra marca; se deja nula con motivo.
            marca_norm, notas = None, notas + ["MARCA_EXCEDE_100"]
        if not marca_norm:
            notas.append("MARCA_AUSENTE")

        ref_norm = normalizar_referencia(it.get("ref_raw")) or None
        ref_src = it.get("ref_source") or "NONE"
        if it.get("ref_raw") and not ref_norm:
            notas.append("REF_SIN_ALFANUMERICOS")
        if ref_norm and len(ref_norm) > 100:
            # FIX: igual que la marca: una referencia truncada sería otra referencia.
            ref_norm, notas = None, notas + ["REF_EXCEDE_100"]
        if not ref_norm:
            ref_src = "NONE"
            notas.append("REF_AUSENTE")

        filas.append({
            "store_id": target["store_id"],
            "scrape_target_id": target.get("id"),
            "ean": None,  # Repuestos no tienen GTIN: nunca se inventa ni se rellena con ceros.
            "name": nombre,
            "brand_name": marca_norm,
            "price": price,
            "list_price": list_price,
            "product_url": it.get("product_url"),
            "image_url": it.get("image_url"),
            # FIX (ADR-03): net_content y unit_base van juntos o no van. Sin contenido neto
            # tampoco se envía unit_base (antes se mandaba "UN" siempre).
            "net_content": None,
            "unit_base": None,
            "scraped_at": ahora,
            "status": "PENDING",  # El scraper solo asigna PENDING/CONFLICT (DECISIONS, tabla de estados).
            "reason": construir_reason(it.get("ref_raw"), ref_src, it.get("brand_src") or "NONE", notas),
            "processed_at": None,
            "run_id": run_id,
            "store_sku": ref_norm,
            "sale_weight_kg": None,
            # FIX: antes se forzaba has_ean=False. En DECISIONS has_ean=false significa "SKU real
            # copiado a ean" y activa la ruta secundaria de Bella Piel; aquí ean es NULL y
            # store_sku es una referencia, no un SKU-EAN. Una estrategia que no informa el
            # booleano lo deja en NULL ("no se rellena todo como false").
            "has_ean": None,
        })
    return filas


def deduplicar_menor_precio(offers: list[dict]) -> list[dict]:
    """Deduplica solo dentro de (tienda, identidad, corrida) por menor precio.

    FIX: la identidad de un repuesto es marca + referencia (ADR-01). La clave anterior usaba
    solo store_sku y fundía dos marcas con la misma referencia; y caía al nombre cuando no
    había referencia, fundiendo productos distintos. Sin referencia no hay identidad: se
    deduplica solo la misma URL. El desempate por menor ID lo aplica el procesador (el ID lo
    asigna la BD al insertar); aquí gana la primera fila vista.
    """
    best: dict[tuple, dict] = {}
    for row in offers:
        if not row.get("name") or row.get("price") is None:
            continue
        if not row.get("run_id"):
            # Filas sin corrida (legado) nunca se agrupan.
            best[("SIN_RUN", id(row))] = row
            continue
        if row.get("store_sku"):
            ident = ("REF", row.get("brand_name") or "", row["store_sku"])
        else:
            ident = ("URL", row.get("product_url") or normalizar_identidad(row["name"]))
        key = (row["store_id"], ident, row["run_id"])
        prev = best.get(key)
        if prev is None or float(row["price"]) < float(prev["price"]):
            best[key] = row
    return list(best.values())


# ---------------------------------------------------------------------------
# Base de datos
# ---------------------------------------------------------------------------
def get_db_conn():
    params = dict(
        host=os.environ["DB_HOST"],
        port=int(os.getenv("DB_PORT", "5432")),
        dbname=os.environ["DB_NAME"],
        user=os.environ["DB_USER"],
        password=os.environ["DB_PASSWORD"],
        sslmode=os.getenv("DB_SSLMODE", "require"),
    )
    if psycopg is not None:
        return psycopg.connect(**params)
    if psycopg2 is not None:
        return psycopg2.connect(**params)
    raise RuntimeError("No hay driver de PostgreSQL instalado (ni psycopg ni psycopg2)")


def cargar_targets(conn, solo_tiendas: str) -> list[dict]:
    permitidas = {t.strip().lower() for t in solo_tiendas.split(",") if t.strip()}
    # FIX: se une con stores y, por defecto, se excluyen tiendas inactivas. Escape explícito
    # PERMITIR_TIENDAS_INACTIVAS=1 para la prueba previa a encender una tienda (DECISIONS,
    # "Antes de encender las tiendas"). Supone la columna stores.active citada en DECISIONS.
    filtro_activa = "" if os.getenv("PERMITIR_TIENDAS_INACTIVAS") == "1" else "AND s.active = true"
    with conn.cursor() as cur:
        cur.execute(
            f"""
            SELECT t.id, t.store_id, t.category_id, t.search_term, t.unit_base, t.target_url
            FROM public.scrape_targets t
            JOIN public.stores s ON s.id = t.store_id
            WHERE t.active = true AND t.category_id = %s AND t.store_id = ANY(%s)
            {filtro_activa}
            ORDER BY t.id
            """,
            (CATEGORY_ID_REPUESTOS, list(STORE_MAP)),
        )
        rows = cur.fetchall()

    targets = [
        {
            "id": r[0], "store_id": r[1], "category_id": r[2],
            "search_term": r[3], "unit_base": r[4], "target_url": r[5],
        }
        for r in rows
    ]
    if permitidas:
        targets = [
            t for t in targets
            if STORE_MAP.get(t["store_id"], {}).get("nombre", "").lower() in permitidas
        ]
    return targets


def diagnosticar_targets(conn, solo_tiendas: str) -> None:
    """FIX: cuando no hay targets, explica por qué (antes solo decía "no se encontraron")."""
    try:
        with conn.cursor() as cur:
            cur.execute(
                """
                SELECT t.store_id, s.active AS tienda_activa, t.active AS target_activo,
                       t.category_id, count(*)
                FROM public.scrape_targets t
                LEFT JOIN public.stores s ON s.id = t.store_id
                WHERE t.store_id = ANY(%s)
                GROUP BY 1, 2, 3, 4 ORDER BY 1, 2, 3, 4
                """,
                (list(STORE_MAP),),
            )
            filas = cur.fetchall()
        conn.rollback()
    except Exception as e:
        print(f"[DIAG] no se pudo consultar: {e}")
        return
    print("[DIAG] (store_id, stores.active, target.active, category_id) -> cantidad:")
    for sid, s_act, t_act, cat, n in filas:
        print(f"[DIAG]   {sid}, {s_act}, {t_act}, {cat} -> {n}")
    if not filas:
        print("[DIAG] No hay scrape_targets para las tiendas 16/17/18: el INSERT no se ejecutó en esta base.")
    if any(f[1] is not True and f[2] is True and f[3] == CATEGORY_ID_REPUESTOS for f in filas):
        print("[DIAG] Hay targets activos cuya tienda tiene stores.active != true. Active la tienda o "
              "exporte PERMITIR_TIENDAS_INACTIVAS=1 (prueba previa a encenderla, según DECISIONS).")
    print(f"[DIAG] SOLO_TIENDAS='{solo_tiendas}' (se comparan nombres en minúsculas: "
          f"{[v['nombre'] for v in STORE_MAP.values()]})")


def abrir_run(conn, run_id: str) -> bool:
    try:
        with conn.cursor() as cur:
            cur.execute(
                "INSERT INTO public.scrape_runs (id, started_at, completed_at) VALUES (%s, now(), null)",
                (run_id,),
            )
        conn.commit()
        return True
    except Exception as e:
        try:
            conn.rollback()
        except Exception:
            pass
        # FIX: antes solo era un WARN y la corrida seguía insertando filas con un run_id que
        # no existe en scrape_runs (lotes huérfanos que el procesador nunca ve cerrados).
        print(f"[ERROR] No se pudo abrir run {run_id}: {e}")
        return False


def cerrar_run(conn, run_id: str) -> bool:
    try:
        conn.rollback()
    except Exception:
        pass
    try:
        with conn.cursor() as cur:
            cur.execute(
                "UPDATE public.scrape_runs SET completed_at = now() WHERE id = %s",
                (run_id,),
            )
        conn.commit()
        return True
    except Exception as e:
        try:
            conn.rollback()
        except Exception:
            pass
        print(f"[WARN] No se pudo cerrar run {run_id}: {e}")
        return False


def insertar_offers(conn, offers: list[dict]) -> int:
    """Inserta un lote en una transacción. Lanza la excepción si falla (FIX: antes la
    tragaba y devolvía 0, y el proceso terminaba en verde)."""
    if not offers:
        return 0
    sql = """
        INSERT INTO public.scraped_offers (
            store_id, scrape_target_id, ean, name, brand_name,
            price, list_price, product_url, image_url, net_content,
            unit_base, scraped_at, status, reason, processed_at,
            run_id, store_sku, sale_weight_kg, has_ean
        ) VALUES (
            %s, %s, %s, %s, %s,
            %s, %s, %s, %s, %s,
            %s, %s, %s, %s, %s,
            %s, %s, %s, %s
        )
    """
    params = [
        (
            o["store_id"],
            o["scrape_target_id"],
            o["ean"][:20] if o.get("ean") else None,
            o["name"],
            o["brand_name"][:100] if o.get("brand_name") else None,
            o["price"],
            o["list_price"],
            o["product_url"],
            o["image_url"],
            o["net_content"],
            # FIX (ADR-03): unit_base solo viaja con net_content; ya no se fuerza "UN".
            (o["unit_base"][:2] if o.get("net_content") is not None and o.get("unit_base") else None),
            o["scraped_at"],
            (o["status"] or "PENDING")[:15],
            o["reason"],
            o["processed_at"],
            o["run_id"],
            o["store_sku"][:100] if o.get("store_sku") else None,
            o["sale_weight_kg"],
            o["has_ean"],  # None / True / False tal cual; sin default.
        )
        for o in offers
    ]
    try:
        with conn.cursor() as cur:
            cur.executemany(sql, params)
        conn.commit()
        return len(params)
    except Exception:
        try:
            conn.rollback()
        except Exception:
            pass
        raise


# ---------------------------------------------------------------------------
# Orquestación
# ---------------------------------------------------------------------------
def main() -> int:
    parser = argparse.ArgumentParser(description="Scraper de repuestos automotrices -> scraped_offers")
    parser.add_argument("--limit-per-target", type=int, default=12, help="Máximo de ítems por target")
    args = parser.parse_args()

    solo_tiendas = os.getenv("SOLO_TIENDAS", "zona repuestera,autoplanet,importadora")
    run_id = str(uuid.uuid4())

    try:
        conn = get_db_conn()
    except Exception as e:
        print(f"[ERROR] No se pudo conectar a la BD: {e}")
        return 1  # FIX: antes `return` (exit 0): GitHub Actions lo marcaba como exitoso.

    print(f"=== SCRAPER REPUESTOS AUTOMOTRICES | run_id={run_id} | solo_tiendas='{solo_tiendas}' ===")
    print(f"User-Agent: {HEADERS['User-Agent']}")

    try:
        if not abrir_run(conn, run_id):
            return 1

        targets = cargar_targets(conn, solo_tiendas)
        print(f"Targets activos (category_id={CATEGORY_ID_REPUESTOS}): {len(targets)}")
        if not targets:
            # Sin objetivos no se probó nada: se cierra la corrida (vacía) y se falla en voz alta.
            # (Criterio conservador del revisor; DECISIONS solo define el fallo por tienda.)
            print("[ALERTA] No se encontraron scrape_targets activos para repuestos.")
            diagnosticar_targets(conn, solo_tiendas)
            cerrar_run(conn, run_id)
            return 1

        cliente = ClienteHTTP()
        stats = {"sin_nombre_o_precio": 0, "sin_stock": 0}
        consultadas: set[int] = set()
        insertados_por_tienda: dict[int, int] = {}
        crudos_total = 0

        for t in targets:
            sid, term = t["store_id"], t["search_term"]
            consultadas.add(sid)
            insertados_por_tienda.setdefault(sid, 0)
            base = STORE_MAP[sid]["base"]
            if cliente.esta_bloqueada(base):
                print(f"  - target_id={t['id']} store_id={sid}: tienda bloqueada en esta corrida, se omite")
                continue
            if not term:
                print(f"  - target_id={t['id']} store_id={sid}: search_term vacío, se omite")
                continue
            try:
                if sid == 16:
                    items = scrape_zona_repuestera(cliente, term, limite=args.limit_per_target)
                elif sid == 17:
                    items = scrape_autoplanet(cliente, term, limite=min(args.limit_per_target, 8))
                elif sid == 18:
                    items = scrape_importadora(cliente, term, limite=args.limit_per_target)
                else:
                    items = []
                crudos_total += len(items)
                print(f"  - target_id={t['id']} store_id={sid} term='{term}' -> {len(items)} crudos")
                filas = preparar_ofertas(items, t, run_id, datetime.now(timezone.utc), stats)
                dedup = deduplicar_menor_precio(filas)
                # FIX: cada target se confirma en su propio lote (DECISIONS, "Corridas,
                # deduplicación y recuperación"). Un corte abrupto conserva lo confirmado y deja
                # la corrida abierta; el procesador no lo toca hasta que se cierre.
                n = insertar_offers(conn, dedup)
                insertados_por_tienda[sid] += n
                print(f"    filas={len(filas)} dedup={len(dedup)} insertadas={n}")
            except Bloqueado as e:
                print(f"  [BLOQUEO] target_id={t['id']} store_id={sid} term='{term}': {e}")
            except Exception as e:
                print(f"  [WARN] target_id={t['id']} store_id={sid} term='{term}' error={e}")

        print(
            f"Ofertas crudas: {crudos_total} | sin nombre/precio: {stats['sin_nombre_o_precio']} "
            f"| sin stock: {stats['sin_stock']} | insertadas por tienda: {insertados_por_tienda}"
        )

        # Recorrido normal terminado: se cierra la corrida aunque algunos objetivos hayan fallado
        # (cerrada no significa exitosa).
        cerrar_run(conn, run_id)

        # FIX: alerta de cero resultados (DECISIONS): una tienda consultada que no inserta nada
        # en toda la corrida => código de salida 1. Antes solo se imprimía y se salía con 0.
        sin_ofertas = sorted(sid for sid in consultadas if insertados_por_tienda.get(sid, 0) == 0)
        if sin_ofertas:
            nombres = [STORE_MAP[s]["nombre"] for s in sin_ofertas]
            print(f"[ALERTA] Tiendas sin ninguna oferta insertada en la corrida: {nombres}")
            return 1
        return 0
    except Exception as e:
        # FIX: el cierre ya no está en un `finally`. Un fallo inesperado deja la corrida
        # ABIERTA (sus lotes no se procesan) y el proceso termina con código 1.
        print(f"[ERROR] Corrida interrumpida; run {run_id} queda abierta: {e}")
        return 1
    finally:
        try:
            conn.close()
        except Exception:
            pass


if __name__ == "__main__":
    sys.exit(main())