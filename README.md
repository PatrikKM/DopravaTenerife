# Doprava Tenerife

Nativní Android aplikace pro sledování odjezdů autobusů **TITSA** na ostrově Tenerife bez závislosti na placených API klíčích.

## Hlavní funkce
- **Odjezdová tabule (Offline GTFS + Živě):** Lokální Room databáze stažená z oficiálního GTFS balíku TITSA kombinovaná s živými odpočty z veřejného webu TITSA a automatickým výpočtem zpoždění.
- **Detail spoje:** Kompletní trasa zastávek s časovou osou (včetně nočních spojů nad `24:00:00`), celková doba jízdy, nástupiště (Dársena) a následujících 5 odjezdů téže linky ve stejném směru.
- **Hlavní uzly ostrova i vlastní zastávky:** Santa Cruz de Tenerife (`9181`), Puerto de la Cruz (`5090`), La Laguna (`2625`), Costa Adeje (`7164`), Los Cristianos, Letiště TFS (`7571`) a TFN + vyhledání libovolné zastávky z GTFS s automatickým párováním obou směrů.
- **TITSA linky (pouze autobusy):** Interaktivní ostrovní diagram autobusových koridorů se zvýrazněnými přestupními uzly `(T)` (bez tramvají) a přehled tras jednotlivých linek.
- **Oblíbené linky & Nastavení:** Rychlý filtr oblíbených linek, volba intervalu obnovování živých dat i týdenní aktualizace GTFS na pozadí přes Wi-Fi (WorkManager).

## Podepisování vydání (Release Signing)
Podpisový klíč (`.jks`) ani `keystore.properties` nejsou součástí repozitáře. Pro lokální podepsaný build `assembleRelease` vytvořte mimo Git soubor `keystore.properties` (viz `.gitignore`):

```properties
storeFile=C:/cesta/k/doprava-tenerife-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Alternativně lze předat proměnné prostředí `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` a `KEY_PASSWORD`.
