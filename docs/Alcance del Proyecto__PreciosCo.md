# Alcance del Proyecto de Software — PreciosCo

Plataforma web para comparación de productos y precios

**Versión 2.2 · Actualización: 28 de noviembre de 2026.** Consolida la visión general, las decisiones de captura y comparación de datos y los cambios de alcance acordados para el Sprint 4. Los requisitos e historias se mantienen en [PreciosCo — Análisis y especificación](<PreciosCo__Analisis y especificacion (historias, modelo de negocio, requisitos y trazabilidad).md>); las decisiones técnicas y su estado de integración, en [DECISIONS.md](DECISIONS.md). Estos tres documentos son las referencias principales; no requieren conservar los informes y guías auxiliares de la conversación.

## 1. Descripción del proyecto

**Descripción general:** transformar un bot de Telegram en una plataforma web que permita comparar productos y precios de supermercados, droguerías, tiendas de cuidado facial y tiendas de repuestos para automóviles, incorporando notificaciones, calificaciones, inteligencia artificial especializada y participación directa de proveedores.

Diseñar y desarrollar una plataforma web que permita a los usuarios consultar, comparar y calificar productos de diferentes establecimientos comerciales. La plataforma mostrará los precios disponibles por supermercado o tienda, identificará las mejores opciones de compra y ofrecerá recomendaciones mediante inteligencia artificial.

El sistema es una evolución del bot de Telegram existente, conservando su función principal de comparación de productos y ampliándolo con una interfaz web, un sistema de notificaciones, nuevos tipos de establecimientos y herramientas para que los proveedores publiquen sus productos y precios.

**Glosario:** Consumidor — persona registrada que consulta y compara precios (rol USER). Visitante — consumidor sin sesión. Proveedor — establecimiento con cuenta comercial (rol SUPPLIER). Administrador — rol ADMIN.

## 2. Objetivo general

Desarrollar una plataforma web que centralice y compare los precios de productos de supermercados, droguerías, tiendas de cuidado facial y tiendas de repuestos para automóviles, permitiendo a los usuarios encontrar las mejores ofertas, recibir alertas de cambios de precio, consultar recomendaciones mediante IA y calificar los productos o establecimientos.

## 3. Objetivos específicos

- Migrar las funcionalidades principales del bot de Telegram a una plataforma web.
- Organizar los productos en categorías como granos, aceites, lácteos, aseo, medicamentos y cuidado facial.
- Comparar productos de supermercados como D1, Jumbo, Éxito y Olímpica.
- Permitir consultas por nombre, marca o categoría y mostrar la mejor opción de compra.
- Incorporar calificaciones y opiniones de los usuarios.
- Implementar notificaciones cuando disminuya el precio de un producto seguido.
- Añadir comparadores para droguerías, tiendas de cuidado facial y tiendas de repuestos para automóviles.
- Incorporar asistentes de IA especializados según la categoría consultada.
- Permitir que las tiendas registren sus productos, precios y disponibilidad como proveedores.
- Facilitar la actualización de la información de productos y precios.

Objetivos del negocio asociados (ver el documento de Análisis y especificación): OB-01 reducir el tiempo y esfuerzo para comparar precios; OB-02 aumentar el ahorro al elegir dónde comprar; OB-03 mejorar la confianza en la información de precios; OB-04 ampliar las compras cubiertas, de supermercados a droguería, cuidado facial y repuestos de automóviles; OB-05 mejorar la confianza en la calidad de productos y establecimientos; OB-06 facilitar que los establecimientos mantengan su oferta actualizada; OB-07 generar ingresos sostenibles mediante un modelo freemium con comparación de precios gratuita.

## 4. Funcionalidades incluidas

### A. Plataforma web para usuarios

- Página de inicio con buscador.
- Registro, inicio de sesión (con correo y contraseña o con una cuenta de Google), cierre de sesión y recuperación de contraseña.
- Perfil básico del usuario.
- Búsqueda por nombre, marca o categoría.
- Filtros por precio, tienda, marca y categoría, con resultados por páginas.
- Comparación de precios entre establecimientos.
- Búsqueda paginada ordenada por porcentaje de ahorro; los precios de un producto en el comparador se muestran de menor a mayor.
- Al entrar a una sección, el buscador carga solo sus categorías y tiendas activas; cambiar de sección limpia los filtros incompatibles.
- Visualización de la fecha en que la tienda confirmó el precio por última vez.
- Enlace a la página del producto en la tienda, junto a cada precio.
- Diseño adaptable para computador, tableta y celular.

### B. Categorías de productos

- Granos y cereales.
- Aceites.
- Lácteos.
- Bebidas.
- Aseo para el hogar.
- Droguería.
- Cuidado facial.
- Repuestos para automóviles.
- Otras categorías definidas durante el análisis.

### C. Comparación de establecimientos

- Supermercados: D1, Jumbo, Éxito y Olímpica.
- Droguerías: Drogas La Rebaja, Farmatodo y Farmanorte, mediante las fuentes públicas admitidas para cada integración.
- Cuidado facial: Cutis, Medipiel y BellaPiel. Se cambió la selección inicial para facilitar la captura con fuentes VTEX. Farmatodo–Cuidado facial, Ánimus Lab y Botanikalia quedaron como propuestas y nunca se implementaron. Los códigos locales requieren resolución de identidad controlada, como en BellaPiel. La planificación del Sprint 4 confirma esta selección sin una tarea adicional de verificación.
- Repuestos para automóviles: Importadoras Asociadas, Autoplanet y Zona Repuestera son las fuentes de la prueba de datos en curso (SCRUM-295). El Sprint 4 incluye la prueba y el scraper. El comparador sigue en backlog, condicionado a la viabilidad de comparar por marca y referencia. Los repuestos de motocicletas quedan fuera del alcance actual.
- Otros proveedores comerciales en fases posteriores.

### D. Calificaciones y comentarios

- Calificación (1 a 5 estrellas) y comentario sobre un producto en una tienda, registrados juntos en una sola acción: no se califica sin comentar ni se comenta sin calificar.
- Un consumidor opina una sola vez por producto en cada tienda; puede editar su calificación y su comentario durante el día siguiente al registro, y eliminar su comentario en cualquier momento (su calificación se conserva, pero ya no puede volver a comentar ese producto en esa tienda).
- Promedio de calificación de productos y de establecimientos (el de un establecimiento se deriva del de sus productos).
- Reporte de comentarios inapropiados, indicando la razón y, si aplica, un detalle; cada reporte queda pendiente hasta que el administrador lo revisa.
- Controles para evitar calificaciones y comentarios repetidos o fraudulentos.

### E. Sistema de notificaciones

- Seguimiento de productos.
- Definición de precio objetivo o alerta ante cualquier reducción.
- Activación y desactivación de notificaciones.
- Consulta de productos seguidos.
- Consulta de mis avisos, con marcado de leído.
- Avisos dentro de la plataforma cuando baje el precio de un producto seguido.
- Avisos por correo electrónico cuando baje el precio de un producto seguido.

### F. Inteligencia artificial

- Avatares flotantes en el lateral derecho para Supermercados, Droguería y Cuidado facial. Cada avatar abre un chat temporal de su sección. El historial se pierde al cerrar el chat o recargar la página. En móvil los avatares se reúnen en un único botón flotante.
- Supermercados. Recomienda dónde comprar una lista según los precios del catálogo y sugiere recetas con preparación e ingredientes disponibles.
- Droguería. Según el catálogo, consulta precios y recomienda únicamente productos que no requieren fórmula médica. Las respuestas incluyen un aviso de que no brindan diagnóstico ni sustituyen al profesional de la salud.
- Cuidado facial. Recomienda productos del catálogo según tipo de piel, necesidades y presupuesto, con el aviso de orientación al consumidor.

### G. Módulo para proveedores

- Creación de cuenta comercial.
- Registro de datos del proveedor.
- Publicación de productos, marcas, categorías y presentaciones; el producto se publica y se muestra de inmediato (ver sección 10, Supuestos).
- Registro de precios y disponibilidad.
- Actualización o eliminación de productos.
- Consulta de productos publicados.
- Consulta de la fecha de última actualización de cada producto.

### H. Panel administrativo

El panel es exclusivo del rol ADMIN. El Sprint 4 contempla un listado general y la gestión completa de clientes, gráficos de clientes activos en tiempo real y promedios, rankings de productos más seguidos y más buscados, CRUD de marcas, productos, tiendas y categorías (HT-26), y gráficas del historial de precios por producto y tienda (HT-27). HT-26 comienza con una evaluación de cuatro horas de una herramienta administrativa integrable. HT-27 usa las series históricas de precios registrados.

La ampliación del panel queda en backlog e incluye consultar el estado de los planes de suscripción, gestionar objetivos de captura y ofertas capturadas, revisar comentarios y reportes, gestionar seguimientos y calificaciones y mantener los mapas de SKU a EAN, los vínculos de SKU con productos y las correcciones de presentación. La carga manual de precios desde el panel queda por definir. Cada recurso aplica las operaciones de creación, consulta, modificación, activación, desactivación o eliminación que correspondan, con los controles de integridad e historial.

- Gestión de usuarios y proveedores.
- Aprobación o rechazo de solicitudes de proveedor.
- Revisión de los productos publicados por un proveedor: conservarlo o darlo de baja.
- Administración de categorías y marcas.
- Revisión de precios.
- Moderación de comentarios reportados.
- Reportes básicos.
- Bloqueo de cuentas.
- Consulta del historial de cambios administrativos, con fecha y responsable.

### I. Captura, validación y revisión de precios

- Scrapers separados para supermercados, droguerías y cuidado facial, con componentes comunes donde corresponde. Capturan observaciones y las guardan en staging; el backend decide si se publican en el catálogo.
- Comparación comercial por GTIN/EAN válido y presentación exacta. Un SKU identifica una oferta dentro de una tienda, no el mismo producto entre establecimientos.
- Equivalencias de códigos locales para tiendas autorizadas, inicialmente BellaPiel: enlazan con productos comerciales existentes y vuelven a comprobar marca, presentación, categoría y nombre.
- Comparación de alimentos vendidos por peso mediante productos genéricos de referencia de 1 kg y asociaciones manuales de SKU, con peso publicado y precio expresado sobre una base comprobada. Incluye carnes y puede extenderse a frutas, verduras y otros productos a granel equivalentes; no convierte automáticamente una categoría completa a peso variable.
- Revisión de presentaciones contradictorias sin elegir por mayoría. El scraper facial conserva la oferta en estado `CONFLICT`, con tamaño nulo y motivo, y entrega evidencia en CSV; esas ofertas no entran al procesador mientras esperan revisión.
- Corridas identificadas y cerradas antes de procesar, deduplicación por tienda/identidad/corrida y conservación del historial por periodos.
- Curaduría mediante SQL y archivos `sku_offers.csv` y `conflictos_tamanos.csv`, sin afirmar que exista ya un panel administrativo para esas tareas.

### J. Planes y suscripción

La incorporación del modelo freemium y de la pasarela de suscripción responde a una exigencia externa de la asignatura Programación Web, registrada en la planificación del Sprint 4.

| Acceso | Comparación de precios | IA y seguimiento | Opiniones |
| --- | --- | --- | --- |
| Visitante sin sesión | Gratuita | Requieren iniciar sesión | Comentar y calificar requiere iniciar sesión |
| Consumidor con plan Gratuito | Gratuita | Hasta 20 consultas de IA y 10 recetas por cuenta al mes, con cupos independientes. Máximo de 200 caracteres por mensaje nuevo (puntos de código Unicode, tras recortar espacios). El historial enviado no cuenta. Hasta 5 productos seguidos simultáneamente. | Permitidas según las reglas de opinión |
| Consumidor con plan Premium | Gratuita | Amplía los límites de IA y seguimiento tras confirmarse la suscripción mediante la pasarela | Permitidas según las reglas de opinión |

El sistema muestra el plan vigente, sus límites y el consumo. Si una acción supera un tope gratuito, la bloquea y ofrece pasar a Premium. El consumo de consultas y el de recetas se muestran por separado. Ambos contadores se reinician mensualmente. La pasarela y los límites concretos de Premium están pendientes de definición.

## 5. Entregables del proyecto

- Documento de análisis: modelo de negocio (objetivos, actores, procesos y reglas), historias de usuario, requisitos funcionales y no funcionales, y matrices de trazabilidad.
- Diseño de arquitectura e interfaz.
- Base de datos de usuarios, productos, tiendas, precios y calificaciones.
- Plataforma web para usuarios.
- Módulos de comparación, calificaciones, notificaciones e IA.
- Módulo para proveedores y panel administrativo.
- Módulo de planes y suscripción Premium con integración de prueba de la pasarela.
- Migración de información o lógica disponible en el bot.
- Pruebas funcionales y de seguridad.
- Manual de usuario y documentación técnica.
- Publicación de la plataforma en un servidor.

## 6 y 7. Requisitos funcionales y no funcionales

Se documentan por separado, con numeración, trazabilidad hacia los objetivos y reglas de negocio, y criterios de prueba, en **PreciosCo — Análisis y especificación**. Esa es la fuente única: este documento no repite el detalle de cada requisito para evitar que ambos se desactualicen entre sí.

## 8. Alcance recomendado por fases

| Fase | Funcionalidades principales |
| --- | --- |
| Fase 1: MVP | Plataforma web, usuarios, categorías, productos, precios y comparación de supermercados. |
| Fase 2 | Calificaciones, comentarios, seguimiento de productos y notificaciones. |
| Fase 3 | Comparadores de droguerías, cuidado facial y repuestos para automóviles. |
| Fase 4 | IA especializada para recetas, supermercados, droguerías y cuidado facial, y planes de suscripción para IA y seguimiento. |
| Fase 5 | Módulo de proveedores y panel administrativo. El Sprint 4 prioriza clientes, actividad, rankings, CRUD de catálogo e historial de precios. La operación ampliada del panel queda en backlog. |
| Fase 6 | Mejoras, reportes e integraciones externas. |

La moderación de comentarios reportados y el bloqueo de cuentas se realizan manualmente en la base de datos hasta disponer de las funciones correspondientes del panel.

## 9. Elementos fuera del alcance

- Aplicación móvil nativa.
- Compra directa, pagos y domicilios de productos.
- Inventario interno de cada supermercado.
- Garantía de disponibilidad física del producto.
- Diagnósticos médicos o dermatológicos realizados por la IA.
- Prescripciones médicas.
- Integración con todas las tiendas existentes.
- Integraciones iniciales con WhatsApp, SMS u otras aplicaciones.
- Administración logística de proveedores.
- Garantía de actualización de precios en tiempo real.
- Publicidad o monetización avanzada, salvo definición explícita.
- Expansión internacional.
- Repuestos para motocicletas en el alcance actual.
- Verificación de compatibilidad de un repuesto con un modelo específico de automóvil (provisional).

El pago de la suscripción Premium a PreciosCo está incluido en el alcance descrito en la sección 4.J.

**Nota:** el sistema mostrará los precios registrados o suministrados por las fuentes disponibles, pero no será responsable de variaciones, errores o diferencias entre el precio publicado y el precio final aplicado por cada establecimiento.

## 10. Supuestos y restricciones

**Supuestos:** los proveedores proporcionarán información correcta y actualizada; se tendrá acceso a la información del bot; la identidad comercial se verificará por EAN/GTIN y presentación; el nombre por sí solo no acredita equivalencia, y los SKU locales o genéricos por peso requieren los controles y asociaciones documentados; las tiendas aceptarán participar; y la IA tendrá acceso a una base de datos organizada. El visitante puede buscar y comparar precios sin registrarse. Los precios se cargan desde una fuente externa (el scraper) o los registra el proveedor, ambos con fecha y fuente. Los productos que publique un proveedor se muestran de inmediato tras su registro; el administrador los revisa después y decide si se conservan o se dan de baja — no requieren aprobación previa, porque esperarla sería lento para el proveedor y dispendioso para el administrador.

**Restricciones:** el presupuesto y el tiempo pueden limitar las categorías iniciales; los precios cambian con frecuencia; algunas tiendas pueden no ofrecer mecanismos oficiales de consulta; será necesario revisar aspectos legales sobre marcas e información comercial; y la calidad de la IA dependerá de los datos disponibles.

**Restricciones del proyecto:**

| ID | Restricción |
| --- | --- |
| RP-01 | La base de datos debe estar alojada en un servicio de base de datos en la nube. |
| RP-02 | La documentación de la API debe mantenerse actualizada con Swagger/OpenAPI. |
| RP-03 | El código fuente debe gestionarse con Git/GitHub y una rama por funcionalidad. |
| RP-04 | Cada integrante usa como máximo 2 conexiones a la base de datos compartida, para evitar el error EMAXCONNSESSION. |

La pasarela del Sprint 4 se integra en modo de prueba para la suscripción Premium. La elección del proveedor se registra al cerrar HT-22.

### Estado operativo y límites actuales

La cobertura de código no equivale a cobertura de datos verificados. Éxito conserva estrategia, pero queda fuera de la selección inicial por bloqueos; las tiendas sin objetivos activos no se capturan. En Repuestos, SCRUM-295 mide 20 productos por tienda. Si menos del 30 % aparece en dos o más tiendas, se replantea el comparador como un listado con buscador por referencia. El scraper debe conservar evidencia de identidad y la publicación automática queda condicionada a que se pueda validar marca y referencia del fabricante.

La calidad depende de objetivos, categorías, equivalencias y pesos curados. No se incluyen asignaciones ficticias de SKU, correcciones automáticas de maestros históricos, equivalencias de medicamentos por ingrediente activo ni conversión supuesta entre gramos y mililitros. La ejecución compartida requiere preflight, migraciones comprobadas y una instancia de procesador designada; el arranque de un backend o un BUILD SUCCESS no certifican datos correctos.

Los errores de desconexión del navegador durante una cancelación se distinguen de los fallos reales del servidor. La cancelación de peticiones obsoletas se conserva para evitar resultados atrasados.

## Stack tecnológico propuesto (puede cambiar)

### 1. Backend — MVP (Fase 1)

| Componente | Tecnología | Por qué / rol en el proyecto |
| --- | --- | --- |
| Lenguaje / Framework | Java 25 + Spring Boot | Framework principal del backend; expone la API REST que consume el frontend |
| ORM | Spring Data JPA + Hibernate | Mapea entidades; las consultas especializadas, índices, restricciones y migraciones también usan SQL versionado |
| Base de datos | PostgreSQL en Supabase | Motor relacional gestionado; requisito del profesor de usar BD en la nube |
| Autenticación | Spring Security + JWT | Cubre registro, inicio de sesión, cierre de sesión y recuperación de contraseña del alcance |
| Búsqueda sin tildes | Extensión `unaccent` de PostgreSQL | La búsqueda por nombre no distingue tildes ni mayúsculas ("cafe" encuentra "Café") y se resuelve en SQL, para poder paginar |
| Documentación de API | Swagger / OpenAPI (springdoc-openapi) | Genera documentación interactiva automática de los endpoints |
| Pruebas manuales de API | Postman | Probar endpoints (GET/POST/PUT/DELETE) antes de tener el frontend listo |
| Inicio de sesión con Google | Spring Security + verificación del ID token de Google | Valida la cuenta de Google y, tras validarla, el backend emite su propio JWT como en el inicio de sesión normal |

### 2. Frontend — MVP (Fase 1)

| Componente | Tecnología | Por qué / rol en el proyecto |
| --- | --- | --- |
| Framework | React + Vite | Interfaz de usuario y navegación sin recargar la página |
| Estilos | CSS con variables (design tokens) | Diseño adaptable (responsive) para computador, tableta y celular |
| Interactividad | fetch() contra la API REST | Consume la API de Spring Boot; maneja filtros, búsqueda y ordenamiento de resultados |

### 3. Fase 2 — Calificaciones, comentarios y notificaciones

| Componente | Tecnología | Por qué / rol en el proyecto |
| --- | --- | --- |
| Validación de calificaciones y comentarios | Lógica en capa Service (Spring Boot) | Evita opiniones repetidas o fraudulentas por usuario, producto y tienda; calificación y comentario se registran juntos |
| Envío de notificaciones | Spring Boot Starter Mail (JavaMailSender) | Avisos por correo electrónico cuando baja el precio de un producto seguido |
| Tareas periódicas | Spring @Scheduled | Revisa periódicamente cambios de precio para disparar alertas |

### 4. Fase 3 — Nuevos comparadores (droguerías, cuidado facial y repuestos)

Se extiende el modelo de datos (categorías raíz Droguería, Cuidado facial y Repuestos; marca, EAN y contenido neto del producto) reutilizando la misma base Spring Boot + PostgreSQL.

| Componente | Tecnología | Por qué / rol en el proyecto |
| --- | --- | --- |
| Carga de precios | Python 3.12 + requests | Catálogo/simulación públicos VTEX y páginas HTML curadas según la tienda; sin navegador automatizado ni APIs privadas de Farmatodo/Farmanorte |
| Tabla de staging | `scraped_offers` en PostgreSQL | El scraper solo escribe datos crudos; el backend los procesa |
| Procesamiento | Servicios Spring + @Scheduled | Valida identidad y presentación, consulta equivalencias/genéricos, procesa solo pendientes elegibles y registra precios por periodos; publica eventos después del commit |
| Ejecución de scrapers | GitHub Actions, disparo manual | Selección por dominio/tienda y artefactos de revisión. La programación diaria y el disparo por push no están habilitados en el workflow nuevo |

### 5. Fase 4 — Inteligencia artificial especializada

| Componente | Tecnología | Por qué / rol en el proyecto |
| --- | --- | --- |
| Consumo de IA | Spring WebClient / RestTemplate | Llama la API de un modelo de IA desde el backend |
| Contexto por sección | Lógica propia (RAG) sobre PostgreSQL | Arma el prompt según la categoría consultando datos reales antes de responder |
| Interfaz de IA | React | Avatares por sección y chat con historial en memoria durante la sesión del panel |
| Planes y suscripción | Backend Spring Boot y pasarela externa por seleccionar | Controla acceso y límites por cuenta y confirma la activación de Premium mediante la integración de prueba |

### 6. Fase 5 y 6 — Proveedores y panel administrativo

Se reutiliza el mismo backend Spring Boot y frontend React, agregando nuevas entidades (Proveedor, Solicitud de aprobación) y vistas protegidas por rol (Spring Security: ADMIN, SUPPLIER, USER).

### 7. Control de versiones y flujo de trabajo

| Componente | Tecnología | Por qué / rol en el proyecto |
| --- | --- | --- |
| Repositorio | Git + GitHub | Control de versiones y colaboración del equipo |
| Flujo de ramas | Feature branches | Ramas feature/ por funcionalidad; sincronización e integración mediante PR hacia develop, y promoción a main según el flujo del equipo |

### 8. Base de datos en la nube

Supabase (PostgreSQL gestionado, con panel visual incluido). La migración desde el modelo del bot (Oracle) ya se definió: cada calificación y cada comentario llevan producto y tienda, ambos obligatorios.

### 9. Herramientas de apoyo

DBeaver o pgAdmin para inspeccionar la base de datos; Docker, opcional, para empaquetar el backend.

## Control de cambios

| Fecha | Sección | Cambio | Motivo |
| --- | --- | --- | --- |
| 30-nov-2026 | 4.J | El tope de 200 caracteres en Gratuito se mide solo sobre el mensaje nuevo; el historial se acota en el servidor. | Definición de tope de plan y no de validación (HU-43, DP-58, DP-59). |
| 16-oct-2026 | Todo el documento | Versión 2.0: se agregó el glosario; las secciones 6 y 7 se reemplazan por una referencia al documento de Análisis y especificación | Evitar que dos documentos describan los mismos requisitos con distinto detalle |
| 16-oct-2026 | 3, 4.A, 4.D, 4.E, 4.G, 4.H | Objetivos del negocio referenciados; cierre de sesión agregado; calificación y comentario unificados en una sola acción, con edición de 1 día y eliminación lógica; dos canales de aviso; fecha de actualización como consulta; revisión posterior de productos de proveedor; bloqueo e historial separados | Alinear con las decisiones tomadas durante la Fase 2 |
| 16-oct-2026 | 8, 10 | Nota de moderación manual hasta la Fase 5; supuestos y restricciones del proyecto (RP) agregados | Resolver inconsistencias de fases y dejar explícitas las restricciones del proyecto |
| 26-oct-2026 | 1, 2, 3, 4.A, 4.B, 4.C, 8, 9, Stack | Comparador de repuestos para vehículos y motos en la Fase 3; inicio de sesión con Google | Decisión del equipo |
| 27-oct-2026 | 4.A | Enlace a la tienda junto a cada precio (RF57) | Funcionalidad ya implementada que no estaba documentada; las plataformas de los antecedentes también la ofrecen |
| 04-nov-2026 | Stack (Fase 3) | Carga de precios con la API VTEX y tabla de staging procesada por el backend; marca, EAN y contenido neto en el modelo | Decisión del equipo en el Sprint 2 |
| 09-nov-2026 | 4.A, Stack (Fase 1 y Fase 3) | Resultados de búsqueda por páginas; la fecha mostrada es la de la última confirmación del precio; búsqueda sin tildes en SQL; precios registrados por periodos | Decisiones del equipo en el Sprint 2 (HU-06b, DP-32 y HT-10) |
| 18-nov-2026 | Visión, funcionalidades, restricciones y stack | Versión 2.1: captura por dominios, identidad secundaria, genéricos por kg, revisión CONFLICT/CSV, filtros por sección y ejecución manual real de Actions; enlaces locales a los documentos principales | Consolidar las decisiones de la entrega sin presentar curaduría o despliegue como completados |
| 20-nov-2026 | 1 a 5, 8 a 10 y stack | Versión 2.2: IA por sección, preselección de fuentes de repuestos de automóvil, planes Gratuito y Premium con cuotas mensuales, y primeras funciones del panel administrativo | Acuerdos del Sprint 4 y exigencia de Programación Web. Actualización documental del 21-nov-2026 |
| 28-nov-2026 | 4.J | Cuotas mensuales independientes para consultas de IA y recetas del plan Gratuito | Alinear el alcance con HT-25, RN-36 y RF60 |
