# J.A.R.V.I.S. — Asistente personal para Android

Un asistente de IA para tu telefono, inspirado en el JARVIS de Iron Man.
Funciona con **tu propia clave API** de Google Gemini (gratis), de OpenRouter o de Groq.
No hay cuentas, no hay suscripciones y tu clave se queda cifrada en tu telefono.

## Que puede hacer

- **Hablar y escuchar**: reconocimiento de voz del telefono y respuestas en voz alta.
- **Manos libres**: di "Jarvis" y luego tu orden, mientras la app esta abierta.
- **Respuestas en vivo**: el texto aparece mientras se escribe y la voz empieza a hablar antes de terminar.
- **Memoria propia**: recuerda tu nombre, tus gustos y lo que le pidas guardar. Puedes ver, anadir y borrar recuerdos en una pantalla propia.
- **Internet**: busca en la web y consulta el clima real de cualquier ciudad.
- **El telefono**: abre apps, abre webs, pone alarmas y temporizadores, enciende la linterna, cambia el volumen, controla la musica, abre el marcador y los mensajes con el texto listo.
- **Contactos y llamadas**: "llama a mama" busca el contacto y abre la llamada.
- **WhatsApp**: abre un chat con el mensaje ya escrito.
- **Calendario**: lee tus proximos eventos.
- **Notificaciones**: lee las notificaciones recientes, si le das acceso.
- **Acceso rapido**: widget en la pantalla de inicio y boton en los ajustes rapidos.
- **Voz a tu gusto**: elige la voz del sistema y la velocidad.
- **Conversacion continua**: guarda el historial del chat y muestra la hora de cada mensaje.

## Instalar el APK

1. Descarga el archivo `JARVIS.apk` de este repositorio (carpeta `apk/`), o el que te entrego en el chat.
2. Pasalo a tu telefono Android (por cable, Google Drive, WhatsApp a ti mismo, etc.).
3. Toca el archivo. Android te pedira permiso para "instalar apps desconocidas": activalo para la app con la que abriste el archivo.
4. Abre JARVIS. La app te pedira permiso de microfono.
5. Elige proveedor, pega tu clave y pulsa **Probar conexion**. Si dice "Conexion correcta", pulsa **Activar JARVIS**.

## Permisos y para que sirven

| Permiso | Para que |
| --- | --- |
| Microfono | Hablar con JARVIS y el modo manos libres |
| Contactos | Buscar a alguien por su nombre |
| Calendario | Leer tus proximos eventos |
| Acceso a notificaciones | Leer las notificaciones recientes |

Los permites desde **Ajustes y voz > Permisos del telefono** dentro de la app. Todos son opcionales: la app funciona sin ellos, solo pierde esas acciones.

Las notificaciones se activan en la pantalla de Android que se abre al pulsar "Dar permiso": busca JARVIS en la lista y activalo.

## Como consigo la clave (gratis)

**Google Gemini** (recomendado):
1. Entra en https://aistudio.google.com/apikey
2. Inicia sesion con tu cuenta de Google.
3. Pulsa **Create API key** y copia la clave (empieza por `AIza...`).
4. Pegala en JARVIS. La app reconoce el proveedor sola.

**OpenRouter**:
1. Entra en https://openrouter.ai/keys
2. Crea una cuenta y pulsa **Create Key**.
3. Copia la clave (empieza por `sk-or-v1-...`).
4. En el campo "Modelo" puedes dejar el que viene o escribir uno con `:free` al final para no gastar.

**Groq** (el mas rapido y con mas cupo diario):
1. Entra en https://console.groq.com/keys
2. Crea una cuenta y pulsa **Create API Key**.
3. Copia la clave (empieza por `gsk_`).
4. JARVIS elige solo el modelo `llama-3.3-70b-versatile`. El plan gratis da 30 peticiones por minuto y 1.000 al dia.

En los tres casos la app reconoce el proveedor por el inicio de la clave: `AIza` es Gemini, `sk-or-` es OpenRouter y `gsk_` es Groq.

## Widget y ajustes rapidos

- **Widget**: manten pulsada la pantalla de inicio, elige "Widgets", busca JARVIS y arrastralo.
- **Ajustes rapidos**: baja la cortina de ajustes, edita los botones y arrastra "JARVIS".

## Compilar tu mismo el APK

Necesitas JDK 17 y el SDK de Android (API 34).

```bash
./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

Para revisar que la app arranca sin cerrarse:

```bash
./gradlew testDebugUnitTest
```

## Como funciona por dentro

- Kotlin + Jetpack Compose.
- `LlmClient` habla con Gemini, OpenRouter o Groq en streaming, y usa las **herramientas oficiales** (function calling) de cada proveedor. Groq y OpenRouter comparten el mismo formato.
- `ToolCatalog` define las acciones que el modelo puede pedir.
- `ActionExecutor` ejecuta esas acciones en el telefono.
- Si un modelo no acepta herramientas, la app cae a un formato de texto simple (`[[ACTION:{...}]]`) sin romper la conversacion.
- `JarvisController` une voz, memoria, herramientas y conversacion.

## Privacidad

- Tu clave API se guarda cifrada con el llavero de Android.
- El historial y la memoria se guardan en archivos privados de la app.
- Solo se envia a internet lo que escribes o dices, directo al proveedor de IA que elijas.
