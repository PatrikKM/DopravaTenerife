package cz.tenerife.doprava.feature.help

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.TransferWithinAStation
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.tenerife.doprava.core.i18n.LocalAppLanguage
import cz.tenerife.doprava.core.i18n.LocalToggleAppLanguage
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.ui.components.DataSourceBadge
import cz.tenerife.doprava.core.ui.components.DelayStatusBadge
import cz.tenerife.doprava.core.ui.components.LanguageFlagButton
import cz.tenerife.doprava.core.ui.theme.BoardBackground
import cz.tenerife.doprava.core.ui.theme.BoardBorder
import cz.tenerife.doprava.core.ui.theme.BoardDivider
import cz.tenerife.doprava.core.ui.theme.BoardMonoStyles
import cz.tenerife.doprava.core.ui.theme.BoardSurface
import cz.tenerife.doprava.core.ui.theme.BoardSurfaceElevated
import cz.tenerife.doprava.core.ui.theme.BoardTextMuted
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.BoardTextSecondary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.core.ui.theme.LedAmberContainer
import cz.tenerife.doprava.core.ui.theme.StatusOnTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HelpScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val toggleLanguage = LocalToggleAppLanguage.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = BoardBackground,
        topBar = {
            Surface(
                color = BoardSurface,
                tonalElevation = 0.dp
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = tr("Zpět", "Back"),
                                tint = BoardTextPrimary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                            contentDescription = null,
                            tint = LedAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Nápověda", "Help"),
                                style = MaterialTheme.typography.titleLarge,
                                color = BoardTextPrimary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                            Text(
                                text = tr(
                                    "Průvodce aplikací Doprava Tenerife",
                                    "Tenerife Transit user guide"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = BoardTextSecondary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
                        LanguageFlagButton(
                            language = lang,
                            onToggleLanguage = toggleLanguage,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                    HorizontalDivider(color = BoardBorder)
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "search_section") {
                HelpSectionCard(
                    icon = Icons.Outlined.Search,
                    title = tr(
                        "1. Vyhledávání zastávek a oba směry",
                        "1. Stop search & both directions"
                    )
                ) {
                    HelpBullet(
                        label = tr("Chytré vyhledávání", "Smart search"),
                        description = tr(
                            "Na úvodní obrazovce napište název města, zastávky nebo kód TITSA. Vyhledávání ignoruje diakritiku i pořadí slov a toleruje vložená slova – například „Punta hidalgo“ najde zastávku PUNTA DEL HIDALGO.",
                            "Type a town, stop name, or TITSA code on the home screen. Search ignores accents and word order, matching across filler words — e.g. “Punta hidalgo” finds PUNTA DEL HIDALGO."
                        )
                    )
                    HelpBullet(
                        label = tr("Oba směry a nástupiště", "Both directions & platforms"),
                        description = tr(
                            "U běžných zastávek (např. San Andrés nebo Punta del Hidalgo) aplikace automaticky seskupuje odjezdy v obou směrech pod označením „Oba směry“ a rozlišuje jednotlivá nástupiště či označníky („Zast.“ / „Dársena“).",
                            "For roadside stops (such as San Andrés or Punta del Hidalgo), opposite-direction poles are automatically grouped under “Both directions”, showing individual stop codes or bays (“Stop” / “Dársena”)."
                        )
                    )
                    HelpBullet(
                        label = tr("Vlastní zastávky a připnutí", "Custom stops & pinning"),
                        description = tr(
                            "Zastávku z lokální databáze GTFS lze kdykoli uložit nebo připnout ikonou špendlíku v horní liště. Nepotřebnou vlastní stanici snadno odeberete v Nastavení.",
                            "Save or pin any stop from the local GTFS database via the bookmark banner at the top bar. You can remove saved custom stations anytime in Settings."
                        )
                    )
                }
            }

            item(key = "board_live_section") {
                HelpSectionCard(
                    icon = Icons.Outlined.Schedule,
                    title = tr(
                        "2. Odjezdová tabule, živá data a zpoždění",
                        "2. Departure board, live data & delays"
                    )
                ) {
                    Text(
                        text = tr(
                            "Aplikace kombinuje oficiální jízdní řády GTFS uložené v telefonu (fungují i zcela offline) s živými odpočty přímo z webu TITSA bez nutnosti API klíčů.",
                            "The app combines official GTFS timetables stored on your phone (working fully offline) with live countdowns fetched directly from TITSA without any API keys."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextSecondary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DataSourceBadge(
                            mode = DataSourceMode.LIVE_TITSA,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        DataSourceBadge(
                            mode = DataSourceMode.OFFLINE_GTFS,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        DataSourceBadge(
                            mode = DataSourceMode.SIMULATION,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                    HelpBullet(
                        label = tr("Význam odpočtů", "Delay indicator meanings"),
                        description = tr(
                            "Zelený štítek znamená odjezd včas (±1 min), oranžový mírné zpoždění (+1 až +5 min) a červený výrazné zpoždění (nad +5 min). Pokud je telefon offline, zobrazuje se plánovaný čas podle GTFS jízdního řádu.",
                            "Green means on time (±1 min), amber indicates slight delay (+1 to +5 min), and red highlights major delays (over +5 min). When offline, scheduled GTFS timetable times are shown."
                        )
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DelayStatusBadge(
                            delayMinutes = 0,
                            isLiveTracked = true,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        DelayStatusBadge(
                            delayMinutes = 3,
                            isLiveTracked = true,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        DelayStatusBadge(
                            delayMinutes = 8,
                            isLiveTracked = true,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        DelayStatusBadge(
                            delayMinutes = 0,
                            isLiveTracked = false,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                    HelpBullet(
                        label = tr("Obnovení dat", "Refreshing data"),
                        description = tr(
                            "Tlačítko Obnovit stáhne pouze rychlé živé odpočty (automaticky každých 45 s podle nastavení). Samotný balík GTFS jízdních řádů stáhnete v menu ⋮ nebo v Nastavení (případně na pozadí přes Wi-Fi).",
                            "The Refresh button fetches quick live countdowns only (automatically every 45 s per Settings). Download the full offline GTFS timetable bundle from the ⋮ menu or Settings (or weekly over Wi-Fi)."
                        )
                    )
                }
            }

            item(key = "detail_section") {
                HelpSectionCard(
                    icon = Icons.Outlined.Route,
                    title = tr(
                        "3. Detail spoje a 5 následujících odjezdů",
                        "3. Trip details & next 5 departures"
                    )
                ) {
                    HelpBullet(
                        label = tr("Trasa spoje", "Trip route"),
                        description = tr(
                            "Po klepnutí na jakýkoli odjezd zobrazíte vertikální časovou osu všech zastávek od výchozí stanice až na konečnou, včetně nástupiště a celkové doby jízdy.",
                            "Tap any departure row to view the full vertical timeline of stops from your boarding station to the terminus, including platform bay and total travel time."
                        )
                    )
                    HelpBullet(
                        label = tr("Následujících 5 spojů", "Next 5 departures"),
                        description = tr(
                            "Ve spodní části detailu najdete 5 nejbližších dalších odjezdů téže linky a směru. Klepnutím na některý z nich se plynule přepnete na jeho trasu bez hromadění historie – tlačítko Zpět vás vždy vrátí na tabuli.",
                            "At the bottom of the detail view are the next 5 departures for the same line and direction. Tap any of them to inspect its route without stacking history — Back always returns to the board."
                        )
                    )
                    HelpBullet(
                        label = tr("Noční spoje a „Zítra“", "Overnight trips & “Tomorrow”"),
                        description = tr(
                            "Pozdní noční spoje (v GTFS nad 24:00) se automaticky formátují na běžný 24h čas a spoje následujícího dne jsou přehledně označeny štítkem „Zítra“.",
                            "Late-night GTFS trips past 24:00 are formatted as standard 24-hour times, and next-day trips are clearly badged as “Tomorrow”."
                        )
                    )
                }
            }

            item(key = "lines_section") {
                HelpSectionCard(
                    icon = Icons.Outlined.DirectionsBus,
                    title = tr(
                        "4. TITSA linky – mapy na celou obrazovku a body (T)",
                        "4. TITSA lines – full-screen maps & (T) hubs"
                    )
                ) {
                    Text(
                        text = tr(
                            "Položka TITSA linky zobrazuje výhradně autobusovou síť ostrova (bez tramvajových linek). Klepnutím na schématický diagram ostrova nebo na mapu konkrétní linky se mapa otevře na celou obrazovku s podporou přiblížení prsty (pinch-to-zoom) a posouvání.",
                            "TITSA lines displays Tenerife's bus network exclusively (excluding trams). Tap the island diagram or any bus route to open a full-screen interactive map with pinch-to-zoom and panning."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = BoardTextSecondary,
                        softWrap = true,
                        maxLines = Int.MAX_VALUE
                    )
                    Surface(
                        color = BoardSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BoardDivider)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(LedAmberContainer)
                                        .border(1.5.dp, LedAmber, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "T",
                                        style = BoardMonoStyles.platformNumber.copy(fontWeight = FontWeight.ExtraBold),
                                        color = LedAmber,
                                        softWrap = false,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = tr(
                                        "Přestupní uzel (Transfer hub) – křížení více hlavních autobusových linek (např. Intercambiador Sta. Cruz, La Laguna, Tejina, Puerto de la Cruz, Costa Adeje).",
                                        "Transfer hub (T) — major bus interchange connecting multiple trunk lines (e.g. Intercambiador Sta. Cruz, La Laguna, Tejina, Puerto de la Cruz, Costa Adeje)."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BoardTextPrimary,
                                    softWrap = true,
                                    maxLines = Int.MAX_VALUE,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(22.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(BoardSurface)
                                            .border(2.dp, StatusOnTime, CircleShape)
                                    )
                                }
                                Text(
                                    text = tr(
                                        "Běžná zastávka na trase (např. Tegueste, Valle de Guerra, Bajamar, Punta del Hidalgo).",
                                        "Regular stop along route (e.g. Tegueste, Valle de Guerra, Bajamar, Punta del Hidalgo)."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BoardTextSecondary,
                                    softWrap = true,
                                    maxLines = Int.MAX_VALUE,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "nearby_location_section") {
                HelpSectionCard(
                    icon = Icons.Outlined.MyLocation,
                    title = tr("5. Moje poloha a Demo režim", "5. My location & Demo mode")
                ) {
                    HelpBullet(
                        label = tr(
                            "3 nejbližší odjíždějící zastávky",
                            "3 nearest departing stops"
                        ),
                        description = tr(
                            "Pokud se nacházíte na Tenerife, tlačítko Moje poloha zobrazí 3 nejbližší zastávky, odkud skutečně odjíždějí autobusy, včetně vzdálenosti a odhadu chůze.",
                            "When you are on Tenerife, My location lists the 3 nearest bus stops with active departing bus lines, showing walking distance and estimated walk time."
                        )
                    )
                    HelpBullet(
                        label = tr(
                            "Kam se dostanete + Google Mapy / Mapy.com",
                            "Destinations + Google Maps / Mapy.com"
                        ),
                        description = tr(
                            "Po rozkliknutí zastávky uvidíte diagram dosažitelných tras, čísla linek a konečné zastávky. Zvolit si můžete pěší navigaci v Google Mapách nebo v Mapy.com (dříve Mapy.cz) zcela bez placených API.",
                            "Expand any stop to inspect its destination diagram, departing bus numbers, and routes. Choose walking navigation in Google Maps or Mapy.com (formerly Mapy.cz) with zero paid APIs."
                        )
                    )
                    HelpBullet(
                        label = tr(
                            "Demo mimo ostrov Tenerife",
                            "Demo outside Tenerife"
                        ),
                        description = tr(
                            "Pokud jste mimo Tenerife (například v ČR), aplikace umožní spustit Demo, náhodně vybere místo na ostrově a předvede plnou funkčnost včetně pěší trasy.",
                            "When outside Tenerife (e.g. in the Czech Republic), launch Demo mode to pick a random island location and test all 3 nearest stops, diagrams, and Google Maps walking directions."
                        )
                    )
                }
            }

            item(key = "route_planner_section") {
                HelpSectionCard(
                    icon = Icons.Outlined.TransferWithinAStation,
                    title = tr("6. Plánovač trasy s přestupy", "6. Route planner with transfers")
                ) {
                    HelpBullet(
                        label = tr("Výchozí a cílová stanice (Odkud -> Kam)", "Origin and destination (From -> To)"),
                        description = tr(
                            "Zadejte libovolnou stanici nebo zastávku TITSA odkud a kam jedete. Aplikace vyhledá přímé autobusy i nejvýhodnější spoje s 1–2 přestupy v reálných jízdních řádech GTFS.",
                            "Enter any TITSA origin and destination stop. The app finds direct buses and optimal 1-2 transfer journeys from real GTFS timetables."
                        )
                    )
                    HelpBullet(
                        label = tr("Přestupní uzly (T) a pěší přesuny", "Transfer hubs (T) & walking links"),
                        description = tr(
                            "Na kartě výsledku vidíte čísla linek, místo přestupu (T), dobu čekání i případnou vzdálenost chůze mezi protisměrnými zastávkami (s navigací přes Google Mapy nebo Mapy.com). Každý úsek lze rovnou otevřít v detailu spoje včetně živých dat nebo v celoobrazovkovém diagramu.",
                            "Each result clearly shows bus line numbers, transfer stop (T), wait time, and short cross-street walks (with Google Maps or Mapy.com navigation). Open any leg in live trip detail or inspect the full-screen route diagram."
                        )
                    )
                }
            }

            item(key = "favorites_controls_section") {
                HelpSectionCard(
                    icon = Icons.Outlined.Star,
                    title = tr(
                        "7. Oblíbené linky, Zpět a Ukončit",
                        "7. Favorite lines, Back & Exit"
                    )
                ) {
                    HelpBullet(
                        label = tr(
                            "Hvězdička ★ a filtr „Jen oblíbené“",
                            "Star ★ & “Favorites only” filter"
                        ),
                        description = tr(
                            "Klepnutím na hvězdičku u spoje nebo v jeho detailu uložíte linku mezi oblíbené. Zapnutím filtru „Jen oblíbené“ na tabuli zobrazíte jen své vybrané linky (lze kombinovat s textovým hledáním).",
                            "Tap the star icon on any departure or detail card to save a favorite line. Toggle the “Favorites only” chip on the board to filter by favorites alongside text search."
                        )
                    )
                    HelpBullet(
                        label = tr("Tlačítko ← Zpět", "← Back button"),
                        description = tr(
                            "V horní liště odjezdové tabule vás vrátí na úvodní obrazovku vyhledávání bez zvolené stanice, odkud můžete ihned vyhledat jiný cíl.",
                            "In the top bar of a departure board, Back returns to the unselected home search screen so you can look up another stop."
                        )
                    )
                    HelpBullet(
                        label = tr("Tlačítko Ukončit", "Exit button"),
                        description = tr(
                            "V horní liště i v menu ⋮ korektně ukončí běh aplikace a uvolní systémové prostředky.",
                            "Available in the top bar and ⋮ menu to cleanly close and terminate the application."
                        )
                    )
                }
            }

            item(key = "timezone_version_section") {
                HelpSectionCard(
                    icon = Icons.Outlined.Public,
                    title = tr(
                        "8. Časové pásmo Atlantic/Canary a jazyk",
                        "8. Atlantic/Canary timezone & language"
                    )
                ) {
                    HelpBullet(
                        label = tr("Kanárský čas", "Canary Islands local time"),
                        description = tr(
                            "Veškeré plánované časy GTFS i živé předpokládané odjezdy se vždy zobrazují v časovém pásmu Kanárských ostrovů (Atlantic/Canary, o 1 hodinu méně než v ČR), i když jste ještě v České republice.",
                            "All scheduled GTFS times and live estimated departures always use the Canary Islands timezone (Atlantic/Canary, WET/WEST) regardless of your phone's timezone."
                        )
                    )
                    HelpBullet(
                        label = tr("Přepínání jazyka (CZ / EN)", "Language toggle (CZ / EN)"),
                        description = tr(
                            "Klepnutím na vlajku v horní liště libovolné obrazovky nebo v Nastavení okamžitě přepnete celou aplikaci mezi češtinou a angličtinou.",
                            "Tap the flag switcher in any top bar or open Settings to switch the entire app between Czech and English immediately."
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = BoardTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tr(
                                "Doprava Tenerife • Verze 1.6.0 • Otevřený projekt bez placených API",
                                "Tenerife Transit • Version 1.6.0 • Open project with zero paid APIs"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = BoardTextMuted,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE
                        )
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun HelpSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = BoardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BoardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = LedAmber,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = BoardTextPrimary,
                    softWrap = true,
                    maxLines = Int.MAX_VALUE
                )
            }
            HorizontalDivider(color = BoardDivider)
            content()
        }
    }
}

@Composable
private fun HelpBullet(
    label: String,
    description: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = Color(0xFFF5E6C8),
            softWrap = true,
            maxLines = Int.MAX_VALUE
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = BoardTextSecondary,
            softWrap = true,
            maxLines = Int.MAX_VALUE
        )
    }
}
