# Sentinel AI - Reporte final del modulo de inteligencia artificial

Fecha: 4 de diciembre de 2026
Responsable: Integrante C

## Capacidades implementadas

- Clasificacion de incidentes mediante Gemini.
- Categoria, prioridad y justificacion estructuradas.
- Fallback mediante reglas cuando Gemini no esta disponible.
- Persistencia de sugerencias en PostgreSQL.
- Revision humana mediante Android Jetpack Compose.
- Aceptacion y correccion de sugerencias.
- Auditoria de las decisiones humanas.
- Asistente inteligente basado en consultas PostgreSQL.
- Proteccion mediante JWT, roles y propiedad del incidente.

## Resultados verificados

| Prueba | Aprobadas | Fallos |
|---|---:|---:|
| Backend Maven | 62 | 0 |
| Android Gradle | 5 | 0 |
| Comprobaciones funcionales de seguridad y persistencia | 11 | 0 |

Total: 78 comprobaciones aprobadas en estos tres conjuntos de pruebas.

## Clasificacion real

Entrada ficticia: vivienda en llamas con personas atrapadas.

Resultado:
- Categoria: Incendio.
- Prioridad: Critica.
- Fuente: IA.
- Justificacion generada por Gemini.

Modelo configurado: gemini-3.1-flash-lite.

## Validacion humana

Incidente 12:
- Sugerencia de incendio con prioridad critica.
- Aceptada por el agente propietario.
- Categoria y prioridad persistidas correctamente.

Incidente 13:
- Sugerencia de arbol caido con prioridad media.
- Corregida por el supervisor a prioridad alta.
- Correccion persistida correctamente.

## Seguridad

- Agente consulta y valida sus propios incidentes: HTTP 200.
- Acceso del agente a sugerencias ajenas: HTTP 403.
- Acceso sin autenticacion: HTTP 401.
- Validacion duplicada: HTTP 409.
- Generacion repetida conserva el mismo identificador.
- Asistente disponible exclusivamente para supervisores.
- La identidad del usuario se obtiene del JWT.
- La clave Gemini permanece en el backend mediante variables de entorno.

## Asistente inteligente

Consulta: Cuantos incidentes criticos hay abiertos?

Resultado observado: 5 incidentes criticos abiertos.
Fuente: POSTGRESQL.

El resultado corresponde al momento de la prueba y cambia
segun los registros existentes en la base de datos.

Las preguntas no soportadas reciben una respuesta explicita,
sin inventar datos.

El asistente reconoce intenciones mediante reglas y ejecuta
consultas predefinidas. No genera SQL libre mediante un LLM.

## Integracion

- Backend Spring Boot 3.4.5.
- PostgreSQL 17.11 con 11 tablas.
- Android Kotlin, Compose y Retrofit.
- APK debug compilado e instalado en dispositivo fisico.
- Integracion con los cambios Android de Entrega 3.

## Evidencia Git

- f768988: revision Android por incidente.
- f342e78: asistente inteligente.
- 2ce1765: integracion Android Entrega 3.
- 33fac55: seguridad de sugerencias y asistente.

## Pendientes de verificacion final

- [x] Coleccion Postman ejecutada: 78 validaciones aprobadas.
- [x] Fallback revalidado y Gemini restaurado.
- Capturar evidencias funcionales en Android.
- Integrar y verificar clasificacion durante sincronizacion offline.
- [x] Rama publicada y Pull Request #19 creado.

La sincronizacion offline depende de la integracion con el
backend correspondiente. No se declara aprobada sin una
prueba completa de extremo a extremo.

Todas las pruebas utilizan datos ficticios de demostracion.
## Resultados finales - 4 de diciembre de 2026

- Backend: 62 pruebas aprobadas, cero fallos.
- Android: 5 pruebas unitarias aprobadas.
- Compilacion e instalacion del APK: exitosas.
- Comprobaciones funcionales previas: 11 aprobadas.
- Newman 6.2.3: 51 solicitudes ejecutadas.
- Validaciones Postman: 78 aprobadas, cero fallos.
- Duracion de la coleccion: 9.8 segundos.
- Tiempo promedio de respuesta: 107 ms.
- Gemini real: fuente IA, categoria 2, prioridad 1.
- Fallback controlado: fuente REGLAS, categoria 4, prioridad 2.
- Gemini restaurado y comprobado despues del fallback.
- PostgreSQL 17.11 conectado correctamente.
- Aceptacion y correccion humana persistidas.
- Restricciones de acceso por JWT y propiedad verificadas.
- Asistente con consultas autorizadas a PostgreSQL verificado.

### Evidencias

- evidencias-ia/08-prueba-fallback.json
- evidencias-ia/09-prueba-gemini.json

La prueba de fallback se realizo deshabilitando temporalmente
el modelo Gemini, no mediante una caida real del proveedor.
Los acentos de las evidencias JSON fueron normalizados debido
a la codificacion de Windows PowerShell.

La integracion automatica de IA durante la sincronizacion
offline permanece pendiente de coordinacion con el backend.

El reporte HTML de Newman se conserva localmente hasta
verificar que no contiene credenciales ni tokens.

## Evidencias visuales finales

- evidencias-ia/01-asistente.png: consulta a PostgreSQL.
- evidencias-ia/02-consulta-no-soportada.png: control de alcance.
- evidencias-ia/03-sugerencia-ia.png: sugerencia pendiente.
- evidencias-ia/04-sugerencia-aceptada.png: aceptacion humana.
- evidencias-ia/06-correccion-agente.png: correccion y reglas de respaldo.
- evidencias-ia/07-resultados-postman.png: 78 validaciones sin fallos.
- evidencias-ia/08-prueba-fallback.json: fallback actualizado.
- evidencias-ia/09-prueba-gemini.json: clasificacion real.

Las ocho evidencias fueron revisadas.
La captura 05 se excluyo por no demostrar la sugerencia.
El reporte HTML permanece local por precaucion.
Pull Request de integracion: #19.
