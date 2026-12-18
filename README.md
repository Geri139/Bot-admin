# Bot admin – natív Android app

Saját képernyős app a bot /admin API-jához (bot-választó, szerver-választó, oldalak, gombok, menük, űrlapok, panelek kirakása, beállítások). Nem weboldal.
Belépés: a bot webcíme + az admin kulcs (STATUS_KULCS). Az app elmenti, következő indításkor magától belép.

## APK GitHubon (nem kell gép)
1. github.com → New repository (pl. `botadmin`, lehet privát) → Create.
2. "uploading an existing file" → húzd be a zip KICSOMAGOLT tartalmát (az `app` mappa, `.github` mappa, a `.gradle.kts` fájlok, `gradle.properties`) → Commit.
   (A `.github/workflows/build.yml` mindenképp menjen fel!)
3. Actions fül → "APK fordítás" → Run workflow (vagy magától elindul a feltöltésre). ~5 perc.
4. Kész futás → alul **Artifacts → BotAdmin-apk** → letöltöd, kicsomagolod, `app-debug.apk` → telepítés a telefonra (engedélyezd az ismeretlen forrást).

## Android Studio-val
File → Open → ez a mappa → Build → Build APK(s). (Az első nyitáskor a Studio magától letölt mindent.)
