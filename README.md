# J.A.R.V.I.S. — Asistente personal para Android

Un asistente de IA para tu telefono, inspirado en el JARVIS de Iron Man.
Funciona con **tu propia clave API** de Google Gemini (gratis) o de OpenRouter.
No hay cuentas, no hay suscripciones y tu clave se queda en tu telefono.

## Que puede hacer

- **Hablar y escuchar**: reconocimiento de voz del telefono y respuestas en voz alta.
- **Memoria propia**: recuerda tu nombre, tus gustos y lo que le pidas que guarde, tambien entre conversaciones.
- **Internet**: busca en la web y consulta el clima real de cualquier ciudad.
- **Controlar el telefono**: abre apps, abre webs, pone alarmas y temporizadores, enciende la linterna, cambia el volumen, controla la musica, abre el marcador y los mensajes con el texto listo.
- **Conversacion continua**: guarda el historial del chat.

## Instalar el APK

1. Descarga el archivo `JARVIS.apk` de este repositorio (carpeta `apk/`), o el que te entrego en el chat.
2. Pasalo a tu telefono Android (por cable, Google Drive, WhatsApp a ti mismo, etc.).
3. Toca el archivo. Android te pedira permiso para "instalar apps desconocidas": activalo para la app con la que abriste el archivo.
4. Abre JARVIS, elige proveedor, pega tu clave y pulsa **Activar JARVIS**.
5. Acepta el permiso de microfono.

## Como consigo la clave (gratis)

**Google Gemini** (recomendado):
1. Entra en https://aistudio.google.com/apikey
2. Inicia sesion con tu cuenta de Google.
3. Pulsa **Create API key** y copia la clave (empieza por `AIza...`).
4. Pegala en JARVIS.

**OpenRouter**:
1. Entra en https://openrouter.ai/keys
2. Crea una cuenta y pulsa **Create Key**.
3. Copia la clave (empieza por `sk-or-v1-...`).
4. En el campo "Modelo" puedes dejar el que viene o escribir uno con `:free` al final para no gastar.

## Compilar tu mismo el APK

Necesitas JDK 17 y el SDK de Android (API 34).

```bash
./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

## Como funciona por dentro

- Kotlin + Jetpack Compose.
- `LlmClient` habla con Gemini o OpenRouter.
- `SystemPrompt` define la personalidad y la lista de acciones.
- `ActionExecutor` ejecuta las acciones en el telefono.
- El modelo pide acciones con un formato simple (`[[ACTION:{...}]]`) y la app devuelve el resultado al modelo antes de responder.

## Privacidad

- Tu clave API se guarda en las preferencias privadas de la app.
- El historial y la memoria se guardan en archivos privados de la app.
- Solo se envia a internet lo que escribes o dices, y va directo al proveedor de IA que elijas.
