# Privacy Policy / Política de Privacidad

**[English](#privacy-policy) · [Español](#política-de-privacidad)**

---

## Privacy Policy

**Effective date:** December 20, 2026  
**Applications:** Interval Timer — Android (`com.sergiovlezh.intervaltimer`) & Web PWA  
**Developer:** Sergio Vélez (`sergiovlezh`)

**Interval Timer** is built with a strict **local-first, zero-backend** architecture. We do not collect, transmit, store on external servers, sell, or share any personal data.

### 1. Information We Do Not Collect
- **No accounts or registration:** You never provide your name, email address, phone number, date of birth, or any personal identifier to use the app.
- **No internet access / Zero external requests:** The Android app does not request the `android.permission.INTERNET` permission. The Web PWA loads zero third-party fonts, CDNs, or tracking scripts and runs offline after your first visit via a local Service Worker cache.
- **No analytics, tracking, or ads:** The app contains zero third-party analytics SDKs, crash-reporting trackers, session-recording tools, or advertising networks.

### 2. Data Stored Locally on Your Device
All data you create in Interval Timer is stored locally inside the app's private storage on your device:
- **Saved timers and workout routines:** Stored in a local SQLite (`Room`) database (`interval_timer.db`) on Android, or in browser `localStorage` on the Web PWA.
- **App preferences:** Theme, accent palette, audio/haptic cues, player controls, and language settings stored in Android `DataStore` (`datastore/`) and `SharedPreferences` (`app_language_prefs.xml` on Android 8–12), or in browser `localStorage` on the Web PWA.
- **Offline cache (Web PWA):** Static app files (`HTML`, `JS`, `CSS`, icons) are cached locally on your device by a Service Worker solely so the app works offline.

### 3. Android System Backup & Device Transfer
Interval Timer supports Android's built-in **Auto Backup** and **Device-to-Device Transfer** strictly for your saved timers, routines, and app preferences so you do not lose your workouts when switching or resetting devices:
- If system backup is enabled in your Android device settings, your operating system may include these app files in your own encrypted Google Account backup.
- The developer has **no access** to your Google Account or your backed-up files. You can disable system backups at any time in your device's Android **Settings → System → Backup**.

### 4. Device Permissions
Interval Timer requests only the minimum Android permissions required for core workout timer functionality:
- **`FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE`:** Keeps an active workout timer running accurately when you lock your screen or switch apps.
- **`POST_NOTIFICATIONS`:** Displays the live active-timer notification with `Pause` / `Resume` and `Stop` controls while a timer is running.
- **`VIBRATE`:** Triggers optional haptic feedback on interval phase transitions.

### 5. External Links
The **About** screen contains optional buttons that open public pages hosted on GitHub or GitHub Pages (such as this Privacy Policy or the open-source repository) using your device's default browser only when you explicitly tap them. Once opened in your browser, GitHub's own privacy policy applies.

### 6. Children's Privacy
Interval Timer does not collect personal information from anyone, including children under the age of 13.

### 7. Your Control & Data Deletion
Because all data resides on your device, you have full control at all times:
- Edit or delete individual timers and routines directly inside the app.
- Erase all local app data via **Android Settings → Apps → Interval Timer → Storage & cache → Clear storage** (or uninstalling) on Android, or via your browser's **Site settings → Clear data** on the Web PWA.

### 8. Changes to This Policy
If future versions of Interval Timer introduce optional features that alter how data is handled, this Privacy Policy will be updated beforehand with a new effective date.

### 9. Contact
If you have any questions about this Privacy Policy, please contact:
- **Developer:** Sergio Vélez (`sergiovlezh`)
- **Email:** [sergio.vlezh@gmail.com](mailto:sergio.vlezh@gmail.com)
- **GitHub Issues:** https://github.com/sergiovlezh/interval-timer/issues

---

## Política de Privacidad

**Fecha de entrada en vigor:** 20 de diciembre de 2026  
**Aplicaciones:** Interval Timer — Android (`com.sergiovlezh.intervaltimer`) y Web PWA  
**Desarrollador:** Sergio Vélez (`sergiovlezh`)

**Interval Timer** está diseñada con una arquitectura estrictamente **local (*local-first*) y sin servidores propios**. No recopilamos, transmitimos, almacenamos en servidores externos, vendemos ni compartimos ningún dato personal.

### 1. Información que NO recopilamos
- **Sin cuentas ni registro:** No necesitas proporcionar nombre, correo electrónico, teléfono, fecha de nacimiento ni ningún identificador personal para usar la aplicación.
- **Sin acceso a internet / Sin peticiones externas:** La aplicación Android no solicita el permiso `android.permission.INTERNET`. La Web PWA no carga fuentes externas, CDNs ni scripts de rastreo, y funciona sin conexión tras tu primera visita gracias a un Service Worker local.
- **Sin analítica, rastreo ni publicidad:** La aplicación no incluye SDKs de analítica de terceros, rastreadores de errores, grabación de sesiones ni redes publicitarias.

### 2. Datos almacenados localmente en tu dispositivo
Toda la información que creas en Interval Timer se guarda de forma privada en el almacenamiento interno de tu dispositivo:
- **Temporizadores guardados y rutinas:** Almacenados en una base de datos local SQLite (`Room`, `interval_timer.db`) en Android, o en `localStorage` del navegador en la Web PWA.
- **Preferencias de la aplicación:** Tema visual, paleta de colores, alertas de sonido/vibración, controles del reproductor e idioma guardados en Android `DataStore` (`datastore/`) y `SharedPreferences` (`app_language_prefs.xml` en Android 8–12), o en `localStorage` del navegador en la Web PWA.
- **Caché sin conexión (Web PWA):** Los archivos estáticos (`HTML`, `JS`, `CSS`, íconos) se guardan localmente mediante un Service Worker únicamente para permitir el uso sin conexión.

### 3. Copia de seguridad del sistema Android y cambio de dispositivo
Interval Timer es compatible con la **Copia de seguridad automática de Android** y la **transferencia entre dispositivos** exclusivamente para tus temporizadores, rutinas y ajustes, de modo que no pierdas tus entrenamientos al cambiar o restablecer tu teléfono:
- Si tienes activada la copia de seguridad del sistema en los ajustes de tu teléfono Android, el sistema operativo puede incluir estos archivos en el respaldo cifrado de tu propia cuenta de Google.
- El desarrollador **no tiene acceso** en ningún momento a tu cuenta de Google ni a tus copias de seguridad. Puedes desactivar este respaldo cuando quieras desde **Ajustes de Android → Sistema → Copia de seguridad**.

### 4. Permisos del dispositivo
Interval Timer solicita únicamente los permisos indispensables para el funcionamiento del cronómetro de entrenamiento:
- **`FOREGROUND_SERVICE` y `FOREGROUND_SERVICE_SPECIAL_USE`:** Mantiene el conteo exacto de una sesión activa cuando bloqueas la pantalla o cambias de aplicación.
- **`POST_NOTIFICATIONS`:** Muestra la notificación activa en tiempo real con controles para `Pausar` / `Reanudar` y `Detener` mientras corre un entrenamiento.
- **`VIBRATE`:** Ejecuta la vibración háptica opcional al cambiar de fase en un intervalo.

### 5. Enlaces externos
La pantalla **Acerca de** incluye botones opcionales que abren páginas públicas alojadas en GitHub o GitHub Pages (como esta Política de Privacidad o el repositorio de código abierto) en el navegador predeterminado de tu dispositivo únicamente cuando los pulsas de forma voluntaria. Al abrirse en tu navegador, aplica la política de privacidad de GitHub.

### 6. Privacidad de menores
Interval Timer no recopila información personal de ningún usuario, incluidos menores de 13 años.

### 7. Control y eliminación de tus datos
Dado que todos los datos viven en tu dispositivo, tienes control total sobre ellos en todo momento:
- Puedes editar o eliminar temporizadores y rutinas individuales directamente desde la aplicación.
- Puedes borrar todos los datos locales desde **Ajustes de Android → Aplicaciones → Interval Timer → Almacenamiento y caché → Borrar almacenamiento** (o desinstalando la app) en Android, o desde los **Ajustes del sitio → Borrar datos** de tu navegador en la Web PWA.

### 8. Cambios en esta política
Si futuras versiones de Interval Timer incorporan funciones opcionales que modifiquen el tratamiento de datos, esta Política de Privacidad se actualizará previamente indicando la nueva fecha de vigencia.

### 9. Contacto
Si tienes preguntas sobre esta Política de Privacidad, puedes escribir a:
- **Desarrollador:** Sergio Vélez (`sergiovlezh`)
- **Correo electrónico:** [sergio.vlezh@gmail.com](mailto:sergio.vlezh@gmail.com)
- **GitHub Issues:** https://github.com/sergiovlezh/interval-timer/issues
