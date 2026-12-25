# Contributing · Colaborar

## English

**Bugs and ideas:** open an Issue or write to la.santa.armadura@gmail.com.

**Fix a translation:** edit the line in `app/src/main/assets/idiomas/<language>.txt`. Keep the line order and leave `{0}`, `{1}` and `\n` as they are.

**Add a language:**
1. Copy `en.txt` using the language code (for example, `pl.txt`) and translate it.
2. Add the code and name in `T.java`, at the same position in `CODES` and `NAMES`.
3. Run `python3 comprobar_idiomas.py`.

**Code:** Java with no dependencies, compiled with SDK 23. Newer APIs are called through reflection.
Never upload signing keys (`.jks`).

By sending a change, you agree that La Santa Armadura may include and distribute it in Rubí. You may fork on GitHub to prepare that change.

---

## Español

**Fallos e ideas:** abre un Issue o escribe a la.santa.armadura@gmail.com.

**Corregir una traducción:** edita la línea en `app/src/main/assets/idiomas/<idioma>.txt`. No cambies el orden de las líneas y conserva `{0}`, `{1}` y `\n`.

**Añadir un idioma:**
1. Copia `en.txt` con el código del idioma (por ejemplo, `pl.txt`) y tradúcelo.
2. Añade el código y el nombre en `T.java`, en la misma posición de `CODES` y `NAMES`.
3. Ejecuta `python3 comprobar_idiomas.py`.

**Código:** Java sin dependencias, compilado con el SDK 23. Lo de versiones posteriores se llama por reflexión.
Nunca subas claves de firma (`.jks`).

Al enviar un cambio, aceptas que La Santa Armadura lo incluya y distribuya en Rubí. Puedes hacer un fork en GitHub para preparar ese cambio.
