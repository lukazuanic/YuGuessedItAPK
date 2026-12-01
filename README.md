# ♫ YuGuessedIt

Android igra u kojoj pogađaš ex-Yu pjesme po kratkom isječku. Što prije pogodiš, to bolje.

## Kako se igra

1. Pritisni **▶ SVIRAJ** i poslušaj isječak.
2. Upiši pjesmu i pritisni **POGODI**, ili pritisni **⏭ PRESKOČI** za dulji isječak.
3. Imaš šest pokušaja. Svaki netočan odgovor ili preskakanje produljuje isječak.

| Pokušaj | 1 | 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|---|
| Duljina isječka | 1 s | 2 s | 4 s | 7 s | 11 s | 16 s |

Oznake uz pokušaje:

| Oznaka | Značenje |
|---|---|
| ✓ | Točan odgovor |
| ♪ | Pogrešna pjesma, ali točan izvođač |
| ✗ | Netočno |
| ⏭ | Preskočeno |

Odgovor se priznaje kao `Izvođač - Naslov` ili samo `Naslov`. Velika i mala slova nisu važna, kvačice nisu obavezne (`djurdjevdan` vrijedi kao `Đurđevdan`), a znakovi `? ' , .` se zanemaruju.

## Mogućnosti

- **Online način:** ugrađeni popis ex-Yu pjesama, uz isječke s iTunesa. Potreban je internet.
- **Moje pjesme:** dodaj vlastite MP3 datoteke, upiši izvođača i naslov te odaberi od koje sekunde pjesma počinje. Radi bez interneta.
- **Prijedlozi pri upisu:** igra nudi pjesme koje odgovaraju upisanom tekstu.
- **Statistika:** trenutni niz, rekord, postotak pobjeda i prosječna duljina isječka. Svaki način ima svoju.
- **Dijeljenje rezultata:** rezultat u obojenim kvadratićima, bez otkrivanja pjesme.
- **Postavke:** ime igrača, svijetla ili tamna tema, hrvatski ili engleski jezik.
- **Okomiti i vodoravni prikaz.**

Primjer podijeljenog rezultata (pogodak iz trećeg pokušaja):

```
YuGuessedIt 🟥🟨🟩⬛⬛⬛ 4s
```

🟩 točno · 🟨 točan izvođač · 🟥 netočno · ⬜ preskočeno · ⬛ neiskorišteno

## Pokretanje

Potrebni su Android Studio i uređaj ili emulator s **Androidom 8.0 (API 26)** ili novijim.

1. Kloniraj ili preuzmi ovaj repozitorij.
2. Otvori mapu u Android Studiju i pričekaj da Gradle završi sinkronizaciju.
3. Pritisni **Run**.

APK i testovi iz naredbenog retka (na Windowsima `gradlew.bat`):

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

APK nastaje u `app/build/outputs/apk/debug/`.

## Tehnologije

Java, XML sučelje s View Bindingom, `MediaPlayer` za reprodukciju, `SharedPreferences` za spremanje igre i iTunes Lookup API za isječke.

## Struktura koda

Datoteke se nalaze u `app/src/main/java/com/example/yuguessedit/`.

| Datoteka | Sadržaj |
|---|---|
| `MainActivity.java` | Zaslon i tijek igre |
| `Game.java` | Pravila igre i popis pjesama |
| `SongAdapter.java` | Prijedlozi pri upisu |
| `MySong.java` | Spremanje vlastitih pjesama |

## Autor

© Luka Žuanić, 2026.

Prava na pjesme pripadaju njihovim izvođačima i izdavačima.
