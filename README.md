# Doprava Tenerife

Nativní Android aplikace pro sledování odjezdů autobusů **TITSA** na ostrově Tenerife bez závislosti na placených API klíčích.

## Hlavní funkce
- **Chytrý plánovač trasy s přestupy (Odkud → Kam):** Lokální vyhledávání přímých spojů i tras s 1–2 přestupy nad GTFS databází bez API klíčů, preference přestupních uzlů `(T)`, chůze mezi blízkými zastávkami (Google Mapy / Mapy.com), interaktivní celoobrazovkový diagram trasy a proklik do detailu spoje se živým zpožděním.
- **Dvojjazyčné rozhraní (CZ / EN):** Okamžité přepínání celé aplikace mezi češtinou a angličtinou bez restartu klepnutím na vlajku v horní liště každé obrazovky nebo v Nastavení (včetně uložení volby v DataStore).
- **Moje poloha & Demo režim:** Bez placených API vyhledá 3 nejbližší odjíždějící autobusové zastávky na Tenerife, po rozkliknutí vykreslí diagram cílových tras včetně přestupů `(T)` (s podporou celé obrazovky) a nabídne pěší navigaci podle výběru v Google Mapách nebo Mapy.com (dříve Mapy.cz). Mimo ostrov lze jedním klepnutím spustit **Demo** s náhodnou polohou na Tenerife.
- **Chytré vyhledávání a obousměrné zastávky:** Výchozí obrazovka vyhledávání s tlačítkem **← Zpět** i **Ukončit**, vyhledáváním bez diakritiky a bez ohledu na vložená slova (např. *„Punta hidalgo“* -> *„PUNTA DEL HIDALGO“*) a automatickým seskupením protisměrných zastávek (`Oba směry`) i nástupišť (`Zast.` / `Dársena`).
- **Odjezdová tabule (Offline GTFS + Živě):** Lokální Room databáze stažená z oficiálního GTFS balíku TITSA kombinovaná s živými odpočty z veřejného webu TITSA a automatickým výpočtem zpoždění.
- **Detail spoje:** Kompletní trasa zastávek s časovou osou (včetně nočních spojů nad `24:00:00`), celková doba jízdy, nástupiště (Dársena) a následujících 5 odjezdů téže linky ve stejném směru.
- **Hlavní uzly ostrova i vlastní zastávky:** Santa Cruz de Tenerife (`9181`), Puerto de la Cruz (`5090`), La Laguna (`2625`), Costa Adeje (`7164`), Los Cristianos, Letiště TFS (`7571`) a TFN, Bajamar / Punta del Hidalgo / San Andrés + vyhledání libovolné zastávky z GTFS.
- **TITSA linky (pouze autobusy, celá obrazovka):** Interaktivní ostrovní diagram autobusových koridorů i skutečné GPS mapy tras se zvýrazněnými přestupními uzly `(T)` (bez tramvají) a celoobrazovkovým zobrazením s pinch-to-zoom.
- **Oblíbené linky, Nastavení a Nápověda:** Rychlý filtr oblíbených linek, volba intervalu obnovování živých dat, týdenní aktualizace GTFS na pozadí přes Wi-Fi (WorkManager) a vestavěný český průvodce **Nápověda**.

## Podepisování vydání (Release Signing)
Podpisový klíč (`.jks`) ani `keystore.properties` nejsou součástí repozitáře. Pro lokální podepsaný build `assembleRelease` vytvořte mimo Git soubor `keystore.properties` (viz `.gitignore`):

```properties
storeFile=C:/cesta/k/doprava-tenerife-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Alternativně lze předat proměnné prostředí `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` a `KEY_PASSWORD`.

## Licence
Tento projekt je šířen pod licencí [MIT](LICENSE).
