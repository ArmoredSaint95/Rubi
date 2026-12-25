<p align="center"><a href="https://github.com/ArmoredSaint95/Rubi/releases/download/v5.0/Rubi.apk"><img src="docs/descargar.svg" width="360" alt="Download APK · Descargar la APK"></a></p>
<p align="center"><img src="docs/icono.png" width="128" alt="Rubí icon"></p>
<h1 align="center">Rubí</h1>
<p align="center">Video and audio player for Android, made for Huawei phones. Your videos and YouTube's website, without Google services (GMS).</p>
<p align="center">☕ <b>Like my work? <a href="https://paypal.me/armadurasanta">Buy me a coffee</a></b> · ¿Te gusta mi trabajo? <a href="https://paypal.me/armadurasanta">Invítame a un café</a></p>
<p align="center"><a href="https://armoredsaint95.github.io/Rubi/"><b>Website</b></a> · <a href="https://armoredsaint95.github.io/Rubi/es/"><b>Web en español</b></a></p>
<p align="center"><a href="#english"><b>English</b></a> · <a href="#español"><b>Español</b></a></p>

## English

### Why it exists

You buy a phone with one of the best screens around and end up without apps, or with worse quality, because of a dispute between governments and companies that has nothing to do with you. The United States defends the restrictions on national security grounds, and Huawei has always denied being a risk. There are opinions of every kind about that, but it's the user who lives with it every day.

Sometimes we users get caught in the middle of disputes between governments. We have nothing to do with them, and we are the ones most affected.

I'm one of those users. That's why I made Rubí and why I'm sharing it: an app that works without Google, to watch your videos in decent quality on your Huawei, and YouTube from its official website.

So you know what to expect: Rubí **does not bypass Widevine** or any other protection. Netflix, Prime Video and other protected content still depend on their own apps.

### What it does

- Plays the videos and audio on your phone, and keeps the sound going with the screen locked.
- 4K and up to 8K when the video has it and the phone can handle it.
- Two-finger zoom right to the corners, speed, timer and playlist.
- Choose your own icon and name for the home screen.
- 10 languages: Spanish, English, French, German, Italian, Portuguese, Russian, Chinese, Japanese and Korean.

### In development (beta)

- HDR
- 120 Hz

I'm working on them and they may not work on your phone. Credits includes a screen test: sending me your result helps improve it.

### YouTube

The **YouTube** tab opens its official website. It stops when the screen locks, doesn't remove ads and doesn't download videos.

### FAQ: Huawei, YouTube and Widevine

**How can I watch YouTube on a Huawei phone without Google services?**
Rubí has a tab that opens YouTube's official website. No GMS, microG or Google Play needed. YouTube decides the quality based on your phone and connection.

**What is Widevine, and why do some Huawei phones play video in low quality?**
Widevine is Google's copy protection (DRM). It has several levels: with L1, platforms usually allow HD or better; with L3, many stay at standard definition (SD). The level depends on the phone and its certification, not on the screen.

**Does Rubí fix Widevine L1 on Huawei?**
No. It doesn't change the Widevine level or improve Netflix, Prime Video or Disney+. It is for what doesn't depend on Widevine: your own videos and regular videos on YouTube's website.

**Does it work on Huawei phones with EMUI?**
It is designed for them and tested on a Huawei Pura 80 Ultra with EMUI 15. HarmonyOS NEXT doesn't install APK files directly.

### Install

Download [`Rubi.apk`](https://github.com/ArmoredSaint95/Rubi/releases/download/v5.0/Rubi.apk), open it on your phone and allow installing apps from that source. Requires Android 6 or later.

### Build

On Ubuntu 24.04:

```bash
sudo apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java android-sdk-platform-23 default-jdk zip
./build.sh Rubi.apk
```

Gradle files for Android Studio are included, but that route is untested.

### Translate

The texts are in `app/src/main/assets/idiomas`. Every file has the same sentence on the same line. See [CONTRIBUTING.md](CONTRIBUTING.md).

### Contact and support

- Ideas and bugs: **la.santa.armadura@gmail.com** or the Issues tab
- Instagram: [@la.santa.armadura](https://www.instagram.com/la.santa.armadura/) and [@luisgonzalezbarbosa](https://www.instagram.com/luisgonzalezbarbosa/)
- ☕ Like my work? [Buy me a coffee](https://paypal.me/armadurasanta)

Independent app, not affiliated with YouTube, Google or Huawei. Their names are trademarks of their owners.
[Privacy](PRIVACY.md) · [Changes](CHANGELOG.md)

© 2026 La Santa Armadura. You may use Rubí and share it unmodified, for free, with credit. You may not sell it or publish it as your own. [License](LICENSE)

---

## Español

### Por qué existe

Te compras un móvil con una de las mejores pantallas que hay y te quedas sin apps, o con peor calidad, por una disputa entre gobiernos y empresas en la que no pintas nada. Estados Unidos defiende las restricciones por seguridad nacional, y Huawei siempre ha negado ser un riesgo. Sobre eso hay opiniones para todos los gustos, pero quien lo sufre a diario es el usuario.

A veces los usuarios nos quedamos en medio de las disputas de los gobiernos. No tenemos nada que ver con ellas y somos los más afectados.

Yo soy uno de esos usuarios. Por eso hice Rubí y por eso la comparto: una app que funciona sin Google, para ver tus vídeos a una calidad decente en tu Huawei, y YouTube desde su web oficial.

Para que sepas qué esperar: Rubí **no se salta Widevine** ni ninguna otra protección. Netflix, Prime Video y otros contenidos protegidos siguen dependiendo de sus propias apps.

### Qué hace

- Reproduce los vídeos y audios de tu móvil, y siguen sonando con la pantalla bloqueada.
- Saca 4K y hasta 8K cuando el vídeo los trae y el móvil puede.
- Zoom con dos dedos hasta las esquinas, velocidad, temporizador y lista.
- Icono y nombre a tu gusto en la pantalla de inicio.
- 10 idiomas: español, inglés, francés, alemán, italiano, portugués, ruso, chino, japonés y coreano.

### En desarrollo (beta)

- HDR
- 120 Hz

Estoy trabajando en ello y puede que no funcione en tu móvil. En Créditos hay una prueba de pantalla: si me mandas el resultado, ayudas a mejorarlo.

### YouTube

La pestaña **YouTube** abre su web oficial. Se para al bloquear la pantalla, no quita anuncios y no descarga vídeos.

### Preguntas frecuentes: Huawei, YouTube y Widevine

**¿Cómo veo YouTube en un Huawei sin servicios de Google?**
Rubí tiene una pestaña que abre la web oficial de YouTube. No necesita GMS, microG ni Google Play. La calidad la decide YouTube según tu móvil y tu conexión.

**¿Qué es Widevine y por qué algunos Huawei ven vídeos en baja calidad?**
Widevine es la protección anticopia (DRM) de Google. Tiene varios niveles: con L1, las plataformas suelen permitir HD o más; con L3, muchas se quedan en definición estándar (SD). El nivel depende del móvil y de su certificación, no de la pantalla.

**¿Rubí arregla Widevine L1 en Huawei?**
No. No cambia el nivel de Widevine ni mejora Netflix, Prime Video o Disney+. Sirve para lo que no depende de Widevine: tus propios vídeos y los vídeos normales de la web de YouTube.

**¿Funciona en móviles Huawei con EMUI?**
Está pensada para ellos y se prueba en un Huawei Pura 80 Ultra con EMUI 15. HarmonyOS NEXT no instala archivos APK directamente.

### Instalar

Descarga [`Rubi.apk`](https://github.com/ArmoredSaint95/Rubi/releases/download/v5.0/Rubi.apk), ábrela en el móvil y permite instalar apps de ese origen. Requiere Android 6 o posterior.

### Compilar

En Ubuntu 24.04:

```bash
sudo apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java android-sdk-platform-23 default-jdk zip
./build.sh Rubi.apk
```

También incluye los archivos de Gradle para abrirlo en Android Studio, aunque esa vía no está probada.

### Traducir

Los textos están en `app/src/main/assets/idiomas`. Cada archivo lleva la misma frase en la misma línea. Mira [CONTRIBUTING.md](CONTRIBUTING.md).

### Contacto y apoyo

- Ideas y fallos: **la.santa.armadura@gmail.com** o la pestaña Issues
- Instagram: [@la.santa.armadura](https://www.instagram.com/la.santa.armadura/) y [@luisgonzalezbarbosa](https://www.instagram.com/luisgonzalezbarbosa/)
- ☕ ¿Te gusta mi trabajo? [Invítame a un café](https://paypal.me/armadurasanta)

App independiente, sin relación con YouTube, Google ni Huawei. Sus nombres son marcas de sus dueños.
[Privacidad](PRIVACY.md) · [Cambios](CHANGELOG.md)

© 2026 La Santa Armadura. Puedes usar Rubí y compartirla gratis sin modificar y citando al autor. No puedes venderla ni publicarla como tuya. [Licencia](LICENSE)
