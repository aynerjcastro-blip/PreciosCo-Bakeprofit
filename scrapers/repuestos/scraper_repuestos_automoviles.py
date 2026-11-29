import argparse
import json
import os
import re
import time
import unicodedata
import uuid
from datetime import datetime, timezone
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

HEADERS = {
    "User-Agent": (
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
        "AppleWebKit/537.36 (KHTML, like Gecko) "
        "Chrome/124.0.0.0 Safari/537.36"
    ),
    "Accept-Language": "es-CO,es;q=0.9,en;q=0.8",
}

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
    norm = normalizar_identidad(val)
    if norm == "ACDEL":
        return "ACDELCO"
    if norm == "BEXUSA":
        return "BEX-USA"
    return norm


def limpiar_sufijos_ref(val: str | None) -> str:
    if not val:
        return ""
    return re.sub(r"[+=]+$", "", val.strip()).strip()


def limpiar_precio(val) -> float | None:
    if val is None:
        return None
    if isinstance(val, (int, float)):
        return round(float(val), 2) if float(val) > 0 else None
    txt = str(val).strip()
    if not txt:
        return None
    if re.fullmatch(r"\d+(\.\d+)?", txt):
        num = float(txt)
        return round(num, 2) if num > 0 else None
    digits = re.sub(r"[^\d]", "", txt)
    return round(float(digits), 2) if digits and float(digits) > 0 else None


def extraer_json_ld(soup: BeautifulSoup) -> dict:
    for s in soup.find_all("script", type="application/ld+json"):
        if not s.string:
            continue
        try:
            data = json.loads(s.string)
            nodos = data if isinstance(data, list) else data.get("@graph", [data])
            for n in nodos:
                if isinstance(n, dict) and n.get("@type") == "Product":
                    marca = (
                        n.get("brand", {}).get("name")
                        if isinstance(n.get("brand"), dict)
                        else n.get("brand")
                    )
                    offers = n.get("offers", {})
                    if isinstance(offers, list):
                        offers = offers[0] if offers else {}
                    price = offers.get("price") if isinstance(offers, dict) else None
                    img = n.get("image")
                    if isinstance(img, list):
                        img = img[0] if img else None
                    return {
                        "name": n.get("name"),
                        "brand": marca,
                        "sku": n.get("sku"),
                        "mpn": n.get("mpn"),
                        "price": price,
                        "image": img,
                    }
        except Exception:
            continue
    return {}


def parsear_heuristica_zr(titulo: str, codigo_interno: str | None) -> tuple[str | None, str | None, str]:
    up = re.sub(r"\s+", " ", sin_tildes(titulo or "").upper()).strip()
    marca = None
    for m in MARCAS_CONOCIDAS:
        m_limpia = re.sub(r"\s+", " ", sin_tildes(m).upper()).strip()
        pat = rf"(?<![A-Z0-9]){re.escape(m_limpia)}(?![A-Z0-9])"
        if re.search(pat, up):
            if m_limpia == "ACDEL":
                marca = "ACDELCO"
            elif m_limpia in ("BEXUSA", "BEX USA"):
                marca = "BEX-USA"
            else:
                marca = m_limpia
            break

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

    if codigo_interno:
        return marca, str(codigo_interno), "STORE_INTERNAL"

    return marca, None, "NONE"


def scrape_importadora(consulta: str, limite: int = 15) -> list[dict]:
    base = STORE_MAP[18]["base"]
    api_url = (
        f"{base}/api/catalog_system/pub/products/search/"
        f"?ft={quote_plus(sin_tildes(consulta))}&_from=0&_to={max(0, limite - 1)}"
    )
    r = requests.get(api_url, headers=HEADERS, timeout=15)
    if r.status_code not in (200, 206):
        return []
    out = []
    for p in r.json()[:limite]:
        items = p.get("items", [])
        sku0 = items[0] if items else {}
        ref_id = sku0["referenceId"][0]["Value"] if sku0.get("referenceId") else None
        ref_raw = limpiar_sufijos_ref(p.get("productReference") or ref_id)
        comm = sku0.get("sellers", [{}])[0].get("commertialOffer", {}) if sku0.get("sellers") else {}
        price = limpiar_precio(comm.get("Price"))
        list_price = limpiar_precio(comm.get("ListPrice")) or price
        img = sku0.get("images", [{}])[0].get("imageUrl") if sku0.get("images") else None
        out.append({
            "name": (p.get("productName") or "").strip(),
            "brand_raw": p.get("brand"),
            "ref_raw": ref_raw,
            "ref_source": "OEM_OR_MFG" if ref_raw else "NONE",
            "price": price,
            "list_price": list_price,
            "product_url": p.get("link") or urljoin(base, f"/{p.get('linkText', '')}/p"),
            "image_url": img,
        })
    return out


def extraer_ref_autoplanet_ficha(sp: BeautifulSoup, titulo: str) -> str | None:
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


def scrape_autoplanet(consulta: str, limite: int = 8) -> list[dict]:
    base = STORE_MAP[17]["base"]
    search_url = f"{base}/?s={quote_plus(sin_tildes(consulta))}&post_type=product"
    r = requests.get(search_url, headers=HEADERS, timeout=15)
    r.raise_for_status()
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
            rp = requests.get(u, headers=HEADERS, timeout=15)
            rp.raise_for_status()
            sp = BeautifulSoup(rp.text, "html.parser")
            jld = extraer_json_ld(sp)
            h1 = sp.find("h1")
            titulo = jld.get("name") or (h1.get_text(" ", strip=True) if h1 else "")
            marca = jld.get("brand")
            if not marca:
                m_marca = re.search(
                    r"(?<![A-Z0-9ÁÉÍÓÚÑ])MARCA\s*[:#]\s*([A-Z0-9ÁÉÍÓÚÑ\-\s]{2,30})",
                    sp.get_text("\n"),
                    re.I,
                )
                if m_marca:
                    marca = m_marca.group(1).strip().splitlines()[0].strip()

            ref_raw = jld.get("mpn") or jld.get("sku")
            if not ref_raw:
                sku_el = sp.select_one(".sku, [itemprop='sku'], .product_meta .sku")
                if sku_el and sku_el.get_text(strip=True):
                    ref_raw = sku_el.get_text(strip=True)

            if not ref_raw:
                ref_raw = extraer_ref_autoplanet_ficha(sp, titulo)

            ref_limpia = limpiar_sufijos_ref(ref_raw)
            price = limpiar_precio(jld.get("price"))
            if price is None:
                p_el = sp.select_one("p.price ins .amount, p.price > .amount, .woocommerce-Price-amount")
                if p_el:
                    price = limpiar_precio(p_el.get_text(" ", strip=True))

            out.append({
                "name": (titulo or "").strip(),
                "brand_raw": marca,
                "ref_raw": ref_limpia,
                "ref_source": "OEM_OR_MFG" if ref_limpia else "NONE",
                "price": price,
                "list_price": price,
                "product_url": u,
                "image_url": jld.get("image"),
            })
        except Exception:
            continue
    return out


def scrape_zona_repuestera(consulta: str, limite: int = 15) -> list[dict]:
    base = STORE_MAP[16]["base"]
    q = quote(sin_tildes(consulta), safe="")
    api_url = f"{base}/api/v1/products/products/?start=1&search={q}&ordering=description"
    headers_zr = {
        **HEADERS,
        "Accept": "application/json, text/plain, */*",
        "Referer": f"{base}/products/?search={q}",
    }
    r = requests.get(api_url, headers=headers_zr, timeout=15)
    r.raise_for_status()
    data = r.json()
    raw_items = (
        data.get("results") or data.get("products") or data.get("data") or []
        if isinstance(data, dict)
        else (data if isinstance(data, list) else [])
    )

    out = []
    for p in raw_items[:limite]:
        if not isinstance(p, dict):
            continue
        titulo = (p.get("name") or p.get("title") or "").strip()
        cod_erp = p.get("code")
        marca_heur, ref_heur, ref_src = parsear_heuristica_zr(titulo, cod_erp)

        raw_price = (
            p.get("discounted_price")
            or p.get("base_price")
            or p.get("price")
            or p.get("sale_price")
            or p.get("precio")
        )
        price = limpiar_precio(raw_price)
        list_price = limpiar_precio(p.get("base_price") or p.get("list_price") or p.get("regular_price")) or price
        prod_id = p.get("id")

        out.append({
            "name": titulo,
            "brand_raw": marca_heur,
            "ref_raw": limpiar_sufijos_ref(ref_heur),
            "ref_source": ref_src,
            "price": price,
            "list_price": list_price,
            "product_url": f"{base}/products/{prod_id}/" if prod_id else f"{base}/products/?search={q}",
            "image_url": p.get("photo_url") or p.get("image") or p.get("image_url"),
        })
    return out


def deduplicar_menor_precio(offers: list[dict]) -> list[dict]:
    best: dict[tuple, dict] = {}
    for row in offers:
        if not row.get("name") or row.get("price") is None:
            continue
        ident = row.get("store_sku") or normalizar_identidad(row.get("name"))
        key = (row["store_id"], ident, row["run_id"])
        prev = best.get(key)
        if prev is None or float(row["price"]) < float(prev["price"]):
            best[key] = row
    return list(best.values())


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
    with conn.cursor() as cur:
        cur.execute(
            """
            SELECT id, store_id, category_id, search_term, unit_base, target_url
            FROM public.scrape_targets
            WHERE active = true AND category_id = 55 AND store_id IN (16, 17, 18)
            ORDER BY id
            """
        )
        rows = cur.fetchall()

    targets = [
        {
            "id": r[0], "store_id": r[1], "category_id": r[2],
            "search_term": r[3], "unit_base": r[4] or "UN", "target_url": r[5],
        }
        for r in rows
    ]
    if permitidas:
        targets = [
            t for t in targets
            if STORE_MAP.get(t["store_id"], {}).get("nombre", "").lower() in permitidas
        ]
    return targets


def abrir_run(conn, run_id: str) -> None:
    try:
        with conn.cursor() as cur:
            cur.execute(
                "INSERT INTO public.scrape_runs (id, started_at, completed_at) VALUES (%s, now(), null)",
                (run_id,),
            )
        conn.commit()
    except Exception as e:
        try:
            conn.rollback()
        except Exception:
            pass
        print(f"[WARN] No se pudo abrir run {run_id}: {e}")


def cerrar_run(conn, run_id: str) -> None:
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
    except Exception as e:
        try:
            conn.rollback()
        except Exception:
            pass
        print(f"[WARN] No se pudo cerrar run {run_id}: {e}")


def insertar_offers(conn, offers: list[dict]) -> int:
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
            (o["unit_base"] or "UN")[:2],
            o["scraped_at"],
            (o["status"] or "PENDING")[:15],
            o["reason"],
            o["processed_at"],
            o["run_id"],
            o["store_sku"][:100] if o.get("store_sku") else None,
            o["sale_weight_kg"],
            o["has_ean"],
        )
        for o in offers
    ]
    try:
        with conn.cursor() as cur:
            cur.executemany(sql, params)
        conn.commit()
        return len(params)
    except Exception as e:
        try:
            conn.rollback()
        except Exception:
            pass
        print(f"[ERROR] Fallo al insertar en scraped_offers: {e}")
        return 0


def main():
    parser = argparse.ArgumentParser(description="Scraper de repuestos automotrices -> scraped_offers")
    parser.add_argument("--limit-per-target", type=int, default=12, help="Máximo de ítems por target")
    args = parser.parse_args()

    solo_tiendas = os.getenv("SOLO_TIENDAS", "zona repuestera,autoplanet,importadora")
    run_id = str(uuid.uuid4())

    try:
        conn = get_db_conn()
    except Exception as e:
        print(f"[ERROR] No se pudo conectar a la BD: {e}")
        return

    print(f"=== SCRAPER REPUESTOS AUTOMOTRICES | run_id={run_id} | solo_tiendas='{solo_tiendas}' ===")
    abrir_run(conn, run_id)

    try:
        targets = cargar_targets(conn, solo_tiendas)
        print(f"Targets activos (category_id=55): {len(targets)}")
        if not targets:
            print("[ALERTA] No se encontraron scrape_targets activos para repuestos.")
            return

        raw_offers: list[dict] = []
        now_dt = datetime.now(timezone.utc)

        for t in targets:
            sid = t["store_id"]
            term = t["search_term"]
            try:
                if sid == 16:
                    items = scrape_zona_repuestera(term, limite=args.limit_per_target)
                elif sid == 17:
                    items = scrape_autoplanet(term, limite=min(args.limit_per_target, 8))
                elif sid == 18:
                    items = scrape_importadora(term, limite=args.limit_per_target)
                else:
                    items = []
            except Exception as e:
                print(f"[WARN] target_id={t.get('id')} store_id={sid} term='{term}' error={e}")
                items = []

            print(f"  - target_id={t.get('id')} store_id={sid} term='{term}' -> {len(items)} crudos")
            for it in items:
                marca_norm = normalizar_marca(it.get("brand_raw")) or None
                ref_norm = normalizar_identidad(it.get("ref_raw")) or None
                ref_src = it.get("ref_source") or ("OEM_OR_MFG" if ref_norm else "NONE")
                raw_offers.append({
                    "store_id": sid,
                    "scrape_target_id": t.get("id"),
                    "ean": None,
                    "name": it["name"],
                    "brand_name": marca_norm,
                    "price": it.get("price"),
                    "list_price": it.get("list_price"),
                    "product_url": it.get("product_url"),
                    "image_url": it.get("image_url"),
                    "net_content": None,
                    "unit_base": t.get("unit_base") or "UN",
                    "scraped_at": now_dt,
                    "status": "PENDING",
                    "reason": f"ref_raw={it.get('ref_raw') or ''}|src={ref_src}",
                    "processed_at": None,
                    "run_id": run_id,
                    "store_sku": ref_norm,
                    "sale_weight_kg": None,
                    "has_ean": False,
                })
            time.sleep(0.2)

        dedup_offers = deduplicar_menor_precio(raw_offers)
        print(f"Ofertas crudas: {len(raw_offers)} | Deduplicadas (menor precio): {len(dedup_offers)}")
        insertados = insertar_offers(conn, dedup_offers)
        print(f"Insertados en public.scraped_offers: {insertados}")

        if insertados == 0:
            print("[ALERTA] 0 ofertas insertadas en scraped_offers.")
    finally:
        cerrar_run(conn, run_id)
        try:
            conn.close()
        except Exception:
            pass


if __name__ == "__main__":
    main()