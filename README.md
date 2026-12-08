# Asistente de Voz (Android)

App nativa para Android que escucha órdenes en español y:

- **Agenda** eventos, recordatorios y tareas en **Google Calendar**.
- Guarda **notas e ideas** en la app (y, si querés, también en Calendar).
- Prepara **mensajes de WhatsApp** al contacto que digas: se abre el chat con el texto escrito y vos tocás Enviar.
- Redacta **emails**: se abre Gmail con destinatario, asunto y texto listos.

La app **no tiene permiso de Internet**. Todo se interpreta en el teléfono.

## Instalar en el teléfono

1. En el teléfono, abrí este enlace y descargá el APK:
   `https://github.com/davidgorosito/EcommerceNODEJS/raw/ccr-0f3a9616-y9561x/releases/AsistenteDeVoz.apk`
2. Abrí el archivo descargado. Android va a pedir permiso para **instalar apps desconocidas** desde el navegador o el gestor de archivos: aceptalo.
3. Abrí **Asistente de Voz** y aceptá los permisos de micrófono, calendario y contactos.

## Voz sin conexión (una sola vez)

Para que el teléfono entienda la voz sin Internet hay que tener descargado el español:

- *Ajustes → Sistema → Idiomas y entrada → Reconocimiento de voz en el dispositivo* → descargar **Español**,
  o bien *Gboard → Escritura por voz → Reconocimiento de voz sin conexión* → **Español**.

Si no está descargado, la app avisa con un mensaje.

## Qué decir

| Para | Ejemplo |
|---|---|
| Recordatorio | "Recordame mañana a las 10 llamar a Juan" |
| Evento | "Agendá reunión con Pedro el viernes a las 3 de la tarde" |
| Fecha exacta | "Turno con el médico el 15 de diciembre a las 9:30" |
| En un rato | "Recordame en media hora sacar la ropa" |
| Tarea | "Tarea comprar pan" |
| Nota / idea | "Nota: comprar regalo para mamá" · "Idea: hacer una app de recetas" |
| WhatsApp | "Mandale un WhatsApp a Juan diciendo que llego tarde" · "WhatsApp a mi mamá: ya salgo" |
| Email | "Mandá un mail a Juan con asunto reunión diciendo que mañana no puedo" |

Antes de ejecutar, la app muestra una tarjeta para revisar y corregir lo que entendió.
También se puede escribir la orden en vez de hablarla.

## Cómo funciona

- `parser/`: intérprete de frases en español (fechas, horas, contactos). Kotlin puro, con pruebas.
- `app/`: la app de Android (Jetpack Compose).
  - Voz: `SpeechRecognizer` del teléfono, primero en modo 100% local y si no, pidiendo modo sin conexión.
  - Calendario: escribe en los calendarios de Google del teléfono (`CalendarContract`), que se sincronizan solos cuando hay señal.
  - WhatsApp: busca el número en tus contactos (usa el número exacto que sincronizó WhatsApp) y abre el chat.
  - Notas: archivo privado de la app.

## Compilar

Requiere JDK 17+ y el SDK de Android (`local.properties` con `sdk.dir=...`).

```bash
./gradlew :parser:test :app:testDebugUnitTest   # pruebas
./gradlew :app:assembleRelease                  # APK en app/build/outputs/apk/release/
```

### Firma

La firma **no** está en el repositorio. Para firmar con tu propia clave, creá `signing/keystore.properties`
(la carpeta `signing/` está en `.gitignore`):

```properties
storeFile=signing/asistente.keystore
storePassword=...
keyAlias=asistente
keyPassword=...
```

Sin ese archivo, el APK de release se firma con la clave debug de la máquina que compila.
Para actualizar la app sin desinstalarla, cada versión tiene que estar firmada con la misma clave.
