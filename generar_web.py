#!/usr/bin/env python3
"""Genera la web de Rubí en docs/ (GitHub Pages). Cambia los textos aquí y ejecuta: python3 generar_web.py"""
import html, json, pathlib
VERSION = '5.0'
BASE = 'https://armoredsaint95.github.io/Rubi/'
REPO = 'https://github.com/ArmoredSaint95/Rubi'
APK = f'{REPO}/releases/download/v{VERSION}/Rubi.apk'
PAY, MAIL = 'https://paypal.me/armadurasanta', 'la.santa.armadura@gmail.com'
D = pathlib.Path(__file__).parent / 'docs'

UI = {
'en': dict(down='Download the app', meta=f'Rubí {VERSION} beta · Android 6 or later · Free', other='Español', home='Home', read='Read more',
  coffee='Like my work?', cup='Buy me a coffee', coffee2='Rubí is free and donations are voluntary. They unlock nothing: they just help me keep going.',
  follow='Follow me', bugs='Ideas or bugs', code='Code on GitHub', priv='Privacy', legal='Independent app, not affiliated with YouTube, Google or Huawei. Their names are trademarks of their owners.'),
'es': dict(down='Descargar la app', meta=f'Rubí {VERSION} beta · Android 6 o posterior · Gratis', other='English', home='Inicio', read='Leer más',
  coffee='¿Te gusta mi trabajo?', cup='Invítame a un café', coffee2='Rubí es gratis y los donativos son voluntarios. No desbloquean nada: solo me ayudan a seguir.',
  follow='Sígueme', bugs='Ideas o fallos', code='Código en GitHub', priv='Privacidad', legal='App independiente, sin relación con YouTube, Google ni Huawei. Sus nombres son marcas de sus dueños.')}

HOME = {
'en': dict(title='Rubí: video player for Huawei without Google services', desc="Free Android player for Huawei phones without GMS. Your videos up to 8K if the phone can, audio with the screen locked, and YouTube's official website.",
  h1='A video player for Huawei, without Google services', lead="Your own videos in the best quality your phone can handle, and YouTube from its official website.",
  story_h='Why it exists', story=["You buy a phone with one of the best screens around and end up without apps, or with worse quality, because of a dispute between governments and companies that has nothing to do with you.",
   "The United States defends the restrictions on national security grounds, and Huawei has always denied being a risk. There are opinions of every kind about that, but it's the user who lives with it every day.",
   "Sometimes we users get caught in the middle of disputes between governments. We have nothing to do with them, and we are the ones most affected. I'm one of those users. That's why I made Rubí and why I'm sharing it."], sign='Luis Barbosa',
  what_h='What it does', what=[("Up to 8K","Plays 4K and 8K when the video has it and your phone can decode it."),("Screen locked","Your own videos and audio keep playing when you lock the phone."),("Zoom to the corners","Spread two fingers and the video fills the whole screen."),("Your icon, your name","Choose how the app looks on your home screen."),("10 languages","It asks you the first time you open it."),("In beta: HDR and 120 Hz","I'm still working on them. They may not work on your phone.")],
  not_h="What it doesn't do", nt="Rubí doesn't bypass Widevine or any other protection, so it won't improve Netflix or Prime Video. The YouTube tab stops when you lock the screen, doesn't remove ads and doesn't download videos.",
  inst_h='How to install it', inst=["Tap <b>Download the app</b> on your phone.","Open <b>Rubi.apk</b> and allow installing apps from your browser.","If Huawei blocks it, search for “Pure mode” in Settings. You decide whether to turn it off, and you can turn it back on afterwards."], more_h='Questions people ask'),
'es': dict(title='Rubí: reproductor de vídeo para Huawei sin servicios de Google', desc='Reproductor gratis para móviles Huawei sin GMS. Tus vídeos hasta 8K si el móvil puede, audio con la pantalla bloqueada y la web oficial de YouTube.',
  h1='Un reproductor de vídeo para Huawei, sin servicios de Google', lead='Tus vídeos con la mejor calidad que aguante tu móvil, y YouTube desde su web oficial.',
  story_h='Por qué existe', story=['Te compras un móvil con una de las mejores pantallas que hay y te quedas sin apps, o con peor calidad, por una disputa entre gobiernos y empresas en la que no pintas nada.',
   'Estados Unidos defiende las restricciones por seguridad nacional, y Huawei siempre ha negado ser un riesgo. Sobre eso hay opiniones para todos los gustos, pero quien lo sufre a diario es el usuario.',
   'A veces los usuarios nos quedamos en medio de las disputas de los gobiernos. No tenemos nada que ver con ellas y somos los más afectados. Yo soy uno de esos usuarios. Por eso hice Rubí y por eso la comparto.'], sign='Luis Barbosa',
  what_h='Qué hace', what=[('Hasta 8K','Reproduce 4K y 8K cuando el vídeo los trae y tu móvil puede descodificarlos.'),('Pantalla bloqueada','Tus propios vídeos y audios siguen sonando al bloquear el móvil.'),('Zoom hasta las esquinas','Separa dos dedos y el vídeo llena toda la pantalla.'),('Tu icono y tu nombre','Elige cómo se ve la app en tu pantalla de inicio.'),('10 idiomas','Te lo pregunta la primera vez que la abres.'),('En beta: HDR y 120 Hz','Sigo trabajando en ello. Puede que no funcione en tu móvil.')],
  not_h='Qué no hace', nt='Rubí no se salta Widevine ni ninguna otra protección, así que no mejora Netflix ni Prime Video. La pestaña de YouTube se para al bloquear la pantalla, no quita anuncios y no descarga vídeos.',
  inst_h='Cómo se instala', inst=['Pulsa <b>Descargar la app</b> desde el móvil.','Abre <b>Rubi.apk</b> y permite instalar apps desde tu navegador.','Si Huawei la bloquea, busca «Modo puro» en Ajustes. Tú decides si lo desactivas, y puedes volver a activarlo después.'], more_h='Lo que pregunta la gente')}

# clave: (carpeta en inglés, carpeta en español)
SLUG = {'yt': ('youtube-huawei-without-google', 'youtube-huawei-sin-google'), 'wv': ('widevine-huawei', 'widevine-huawei')}
ART = {
'yt': {
'en': ('How to watch YouTube on a Huawei without Google services', "Ways to watch YouTube on a Huawei phone without GMS: the official website, Rubí, and what to expect from each.", [
 (None, "You can watch YouTube on a Huawei without Google services by opening its official website. You don't need Google Play. What usually fails without them is YouTube's own app."),
 ('In the browser', "Go to youtube.com in Huawei's browser or any other. It is the simplest way and needs no installation."),
 ('With Rubí', "Rubí has a tab that opens that same official website, next to a player for the videos on your phone. You will see YouTube's ads as usual, and it stops when you lock the screen. YouTube decides the quality based on your phone and connection."),
 ('Other methods', "Some people use microG or GBox to run apps that expect Google services. They are separate projects: check who makes them and what permissions they ask for before you sign in with your account."),
 ('Can I watch in 4K?', "It depends on the video, the phone and what YouTube offers its website. A 4K option needs a chip that can decode the format YouTube sends. If it can't, the video stutters or the option doesn't appear.")]),
'es': ('Cómo ver YouTube en un Huawei sin servicios de Google', 'Formas de ver YouTube en un móvil Huawei sin GMS: la web oficial, Rubí y qué esperar de cada una.', [
 (None, 'Puedes ver YouTube en un Huawei sin servicios de Google abriendo su web oficial. No hace falta Google Play. Lo que suele fallar sin ellos es la app de YouTube.'),
 ('En el navegador', 'Entra en youtube.com con el navegador de Huawei o con cualquier otro. Es lo más sencillo y no hay que instalar nada.'),
 ('Con Rubí', 'Rubí tiene una pestaña que abre esa misma web oficial, junto a un reproductor para los vídeos de tu móvil. Verás los anuncios de YouTube como siempre, y se para al bloquear la pantalla. La calidad la decide YouTube según tu móvil y tu conexión.'),
 ('Otros métodos', 'Hay quien usa microG o GBox para abrir apps que esperan los servicios de Google. Son proyectos ajenos: mira quién los hace y qué permisos piden antes de entrar con tu cuenta.'),
 ('¿Puedo verlo en 4K?', 'Depende del vídeo, del móvil y de lo que YouTube ofrezca a su web. Para el 4K, el chip tiene que saber descodificar el formato que envía YouTube. Si no puede, el vídeo va a tirones o la opción no aparece.')])},
'wv': {
'en': ('Widevine on Huawei: why some apps look worse', 'What Widevine L1 and L3 mean on a Huawei phone, what they affect, and what they don’t.', [
 (None, "If Netflix or Prime Video look blurry on your Huawei, the cause is often Widevine, Google's copy protection. The screen has nothing to do with it."),
 ('L1 and L3', "Widevine has security levels. With L1, platforms usually allow HD or better. With L3, many stay at standard definition. The level depends on the phone and its certification, and each platform sets its own rules."),
 ('How to check yours', "Netflix and Prime Video usually show it in their settings, in the playback or device information section. There are also free apps that read it, often called “DRM info”."),
 ('Can an app raise it to L1?', "No. The level comes from the phone's hardware and certification. Be wary of any app that promises to change it. Rubí doesn't do it either."),
 ("What Widevine doesn't affect", "Your own videos and regular YouTube videos don't depend on Widevine. That is what Rubí is for: it plays your files at the highest resolution your phone can decode, and opens YouTube's official website.")]),
'es': ('Widevine en Huawei: por qué algunas apps se ven peor', 'Qué significan Widevine L1 y L3 en un móvil Huawei, a qué afectan y a qué no.', [
 (None, 'Si Netflix o Prime Video se ven borrosos en tu Huawei, la causa suele ser Widevine, la protección anticopia de Google. La pantalla no tiene nada que ver.'),
 ('L1 y L3', 'Widevine tiene niveles de seguridad. Con L1, las plataformas suelen permitir HD o más. Con L3, muchas se quedan en definición estándar. El nivel depende del móvil y de su certificación, y cada plataforma pone sus normas.'),
 ('Cómo ver el tuyo', 'Netflix y Prime Video suelen mostrarlo en sus ajustes, en la parte de reproducción o de información del dispositivo. También hay apps gratuitas que lo leen, normalmente llamadas «DRM info».'),
 ('¿Puede una app subirlo a L1?', 'No. El nivel viene del hardware y la certificación del móvil. Desconfía de cualquier app que prometa cambiarlo. Rubí tampoco lo hace.'),
 ('A qué no afecta Widevine', 'Tus propios vídeos y los vídeos normales de YouTube no dependen de Widevine. Para eso está Rubí: reproduce tus archivos a la resolución más alta que tu móvil pueda descodificar y abre la web oficial de YouTube.')])}}

CSS = '''*{box-sizing:border-box}html{scroll-behavior:smooth;-webkit-text-size-adjust:100%}
body{margin:0;background:#FBF8F7;color:#241718;font:18px/1.6 "Segoe UI",Roboto,"Helvetica Neue",Arial,sans-serif}
a{color:#A50D18}a:focus-visible{outline:3px solid #241718;outline-offset:3px;border-radius:6px}
.w{max-width:1040px;margin:0 auto;padding:0 22px}
.hero{background:#8E0A14;color:#fff;position:relative;overflow:hidden}
.hero svg.f{position:absolute;inset:0;width:100%;height:100%}.hero .w{position:relative}
nav{display:flex;justify-content:space-between;align-items:center;padding:18px 0}nav a{color:#fff;text-decoration:none;padding:8px 0}nav .l{text-decoration:underline;text-underline-offset:4px}
nav .b{display:flex;align-items:center;gap:10px;font-weight:700;font-size:20px}nav img{width:36px;height:36px;border-radius:10px}
h1{font-size:clamp(2.1rem,6.4vw,4rem);line-height:1.06;letter-spacing:-.025em;margin:5vh 0 18px;max-width:15em;text-wrap:balance}
.art h1{font-size:clamp(1.9rem,5vw,3rem);margin-bottom:38px}
.lead{font-size:clamp(1.1rem,2.6vw,1.35rem);max-width:32em;margin:0 0 30px}
.d{display:inline-flex;align-items:center;gap:14px;background:#fff;color:#8E0A14;font-weight:700;font-size:1.25rem;text-decoration:none;padding:17px 30px;border-radius:999px}
.d:hover{background:#FFE9E7}.d.r{background:#A50D18;color:#fff}.d.r:hover{background:#8E0A14}.hero a:focus-visible{outline-color:#fff}
.m{margin:14px 0 0;font-size:.95rem}.hero .m{padding-bottom:9vh}
h2{font-size:clamp(1.5rem,4vw,2.1rem);line-height:1.2;letter-spacing:-.015em;margin:0 0 20px}section{padding:64px 0 0}
.story{display:grid;gap:0 60px}.story p{margin:0 0 18px;max-width:36em}.story p:first-child{font-size:1.3rem;line-height:1.5}
.sg{font-weight:700}
dl{margin:0;display:grid;gap:0 60px}dl div{border-top:1px solid #E5D6D4;padding:18px 0}dt{font-weight:700}dd{margin:4px 0 0;color:#5B4647}
.no{background:#F3E4E2;border-radius:18px;padding:28px}.no h2{font-size:1.4rem;margin-bottom:10px}.no p{margin:0;max-width:44em}
ol{padding-left:1.3em;margin:0 0 28px;max-width:40em}li{margin:0 0 12px;padding-left:6px}
.q{display:grid;gap:14px}.q a{display:block;border:1px solid #E0CCCA;background:#fff;border-radius:16px;padding:20px 22px;font-weight:700;text-decoration:none;font-size:1.1rem}.q a:hover{border-color:#A50D18}
.q span{display:block;font-weight:400;color:#5B4647;font-size:1rem;margin-top:4px}
.txt{max-width:40em}.txt h2{font-size:1.45rem;margin:38px 0 8px}.txt p{margin:0 0 14px}
footer{margin-top:72px;background:#241718;color:#F3E4E2;padding:52px 0 44px}footer a{color:#fff}footer h2{margin-bottom:8px}
.cup{display:inline-block;background:#C9202B;color:#fff;font-weight:700;text-decoration:none;padding:13px 24px;border-radius:999px;margin:8px 0 34px}.cup:hover{background:#A50D18}
.ln{display:flex;flex-wrap:wrap;gap:6px 26px}.ln a{padding:8px 0}.lg{font-size:.9rem;color:#CDB6B4;margin:26px 0 0;max-width:46em}
@media(min-width:760px){.story{grid-template-columns:1fr 2fr}dl{grid-template-columns:1fr 1fr}.q{grid-template-columns:1fr 1fr}section{padding-top:92px}}
@media(prefers-reduced-motion:reduce){html{scroll-behavior:auto}}'''
FACETS = '<svg class="f" viewBox="0 0 1200 700" preserveAspectRatio="xMidYMid slice" aria-hidden="true"><path fill="#A50D18" d="M700 0h500v300L860 250z"/><path fill="#C9202B" d="M860 250 1200 300 960 700z"/><path fill="#B5141F" d="M1200 300v400H960z"/><path fill="#99101A" d="M700 0 860 250 560 700H300z"/><path fill="#84080F" d="M860 250 960 700H560z"/><path fill="#7A0710" d="M0 0h700L300 700H0z"/></svg>'
ARROW = '<svg width="24" height="26" viewBox="0 0 24 26" fill="none" stroke="currentColor" stroke-width="3.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 2v14M5 10l7 7 7-7M3 24h18"/></svg>'

def url(lang, key=None):
    return BASE + ('es/' if lang == 'es' else '') + (SLUG[key][lang == 'es'] + '/' if key else '')
def page(lang, key, title, desc, hero, body, ld):
    u, o = UI[lang], 'es' if lang == 'en' else 'en'; e = html.escape; root = '../' * url(lang, key)[len(BASE):].count('/')
    alt = ''.join(f'<link rel="alternate" hreflang="{h}" href="{url(l, key)}">' for h, l in (('en', 'en'), ('es', 'es'), ('x-default', 'en')))
    return f'''<!DOCTYPE html>
<html lang="{lang}"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>{e(title)}</title><meta name="description" content="{e(desc)}"><meta name="theme-color" content="#7A0710">
<link rel="canonical" href="{url(lang, key)}">{alt}<link rel="icon" href="{root}icono.png">
<meta property="og:type" content="website"><meta property="og:title" content="{e(title)}"><meta property="og:description" content="{e(desc)}"><meta property="og:url" content="{url(lang, key)}"><meta property="og:image" content="{BASE}portada.png"><meta name="twitter:card" content="summary_large_image">
<link rel="stylesheet" href="{root}estilo.css"><script type="application/ld+json">{json.dumps(ld, ensure_ascii=False)}</script></head>
<body><header class="hero{' art' if key else ''}">{FACETS}<div class="w"><nav><a class="b" href="{url(lang)}"><img src="{root}icono.png" alt="">Rubí</a><a class="l" href="{url(o, key)}" hreflang="{o}" lang="{o}">{u['other']}</a></nav>{hero}</div></header>
<main class="w">{body}</main>
<footer><div class="w"><h2>{u['coffee']}</h2><p>{u['coffee2']}</p><a class="cup" href="{PAY}">☕ {u['cup']}</a>
<div class="ln"><span style="padding:8px 0">{u['follow']}:</span><a href="https://www.instagram.com/la.santa.armadura/">@la.santa.armadura</a><a href="https://www.instagram.com/luisgonzalezbarbosa/">@luisgonzalezbarbosa</a></div>
<div class="ln"><a href="mailto:{MAIL}">{u['bugs']}: {MAIL}</a><a href="{REPO}">{u['code']}</a><a href="{REPO}/blob/main/PRIVACY.md">{u['priv']}</a></div>
<p class="lg">{u['legal']}<br>© 2026 La Santa Armadura</p></div></footer></body></html>
'''
def save(lang, key, text):
    f = D / url(lang, key)[len(BASE):] / 'index.html'; f.parent.mkdir(parents=True, exist_ok=True); f.write_text(text, encoding='utf-8')

for lang in ('en', 'es'):
    h, u = HOME[lang], UI[lang]
    btn = lambda c='': f'<a class="d{c}" href="{APK}">{ARROW}{u["down"]}</a>'
    body = f'<section class="story"><h2>{h["story_h"]}</h2><div>' + ''.join(f'<p>{p}</p>' for p in h['story']) + f'<p class="sg">{h["sign"]}</p></div></section>'
    body += f'<section><h2>{h["what_h"]}</h2><dl>' + ''.join(f'<div><dt>{a}</dt><dd>{b}</dd></div>' for a, b in h['what']) + '</dl></section>'
    body += f'<section><div class="no"><h2>{h["not_h"]}</h2><p>{h["nt"]}</p></div></section>'
    body += f'<section><h2>{h["inst_h"]}</h2><ol>' + ''.join(f'<li>{x}</li>' for x in h['inst']) + f'</ol>{btn(" r")}<p class="m">{u["meta"]}</p></section>'
    body += f'<section><h2>{h["more_h"]}</h2><div class="q">' + ''.join(f'<a href="{url(lang, k)}">{ART[k][lang][0]}<span>{ART[k][lang][1]}</span></a>' for k in ART) + '</div></section>'
    ld = {'@context': 'https://schema.org', '@type': 'SoftwareApplication', 'name': 'Rubí', 'operatingSystem': 'Android 6.0+', 'applicationCategory': 'MultimediaApplication', 'softwareVersion': VERSION, 'description': h['desc'], 'inLanguage': lang, 'url': url(lang), 'downloadUrl': APK, 'author': {'@type': 'Person', 'name': 'Luis Barbosa'}, 'offers': {'@type': 'Offer', 'price': '0', 'priceCurrency': 'EUR'}}
    save(lang, None, page(lang, None, h['title'], h['desc'], f'<h1>{h["h1"]}</h1><p class="lead">{h["lead"]}</p>{btn()}<p class="m">{u["meta"]}</p>', body, ld))
    for k in ART:
        t, d, parts = ART[k][lang]
        body = '<section class="txt">' + ''.join((f'<h2>{a}</h2>' if a else '') + f'<p>{b}</p>' for a, b in parts) + f'<p style="margin-top:36px">{btn(" r")}</p><p class="m">{u["meta"]}</p></section>'
        ld = {'@context': 'https://schema.org', '@type': 'Article', 'headline': t, 'description': d, 'inLanguage': lang, 'url': url(lang, k), 'image': BASE + 'portada.png', 'author': {'@type': 'Person', 'name': 'Luis Barbosa'}}
        save(lang, k, page(lang, k, f'{t} | Rubí', d, f'<h1>{t}</h1>', body, ld))
(D / 'estilo.css').write_text(CSS, encoding='utf-8'); (D / '.nojekyll').write_text('')
(D / 'sitemap.xml').write_text('<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n' + ''.join(f'<url><loc>{url(l, k)}</loc></url>\n' for k in (None, *ART) for l in ('en', 'es')) + '</urlset>\n')
print('Web generada en docs/')
