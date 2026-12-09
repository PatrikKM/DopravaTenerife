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
import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.ui.components.DataSourceBadge
import cz.tenerife.doprava.core.ui.components.DelayStatusBadge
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
                                contentDescription = "Zpět",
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
                                text = "Nápověda",
                                style = MaterialTheme.typography.titleLarge,
                                color = BoardTextPrimary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                            Text(
                                text = "Průvodce aplikací Doprava Tenerife",
                                style = MaterialTheme.typography.labelSmall,
                                color = BoardTextSecondary,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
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
                    title = "1. Vyhledávání zastávek a oba směry"
                ) {
                    HelpBullet(
                        label = "Chytré vyhledávání",
                        description = "Na úvodní obrazovce napište název města, zastávky nebo kód TITSA. Vyhledávání ignoruje diakritiku i pořadí slov a toleruje vložená slova – například „Punta hidalgo“ najde zastávku PUNTA DEL HIDALGO."
                    )
                    HelpBullet(
                        label = "Oba směry a nástupiště",
                        description = "U běžných zastávek (např. San Andrés nebo Punta del Hidalgo) aplikace automaticky seskupuje odjezdy v obou směrech pod označením „Oba směry“ a rozlišuje jednotlivá nástupiště či označníky („Zast.“ / „Dársena“)."
                    )
                    HelpBullet(
                        label = "Vlastní zastávky a připnutí",
                        description = "Zastávku z lokální databáze GTFS lze kdykoli uložit nebo připnout ikonou špendlíku v horní liště. Nepotřebnou vlastní stanici snadno odeberete v Nastavení."
                    )
                }
            }

            item(key = "board_live_section") {
                HelpSectionCard(
                    icon = Icons.Outlined.Schedule,
                    title = "2. Odjezdová tabule, živá data a zpoždění"
                ) {
                    Text(
                        text = "Aplikace kombinuje oficiální jízdní řády GTFS uložené v telefonu (fungují i zcela offline) s živými odpočty přímo z webu TITSA bez nutnosti API klíčů.",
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
                        label = "Význam odpočtů",
                        description = "Zelený štítek znamená odjezd včas (±1 min), oranžový mírné zpoždění (+1 až +5 min) a červený výrazné zpoždění (nad +5 min). Pokud je telefon offline, zobrazuje se plánovaný čas podle GTFS jízdního řádu."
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
                        label = "Obnovení dat",
                        description = "Tlačítko Obnovit stáhne pouze rychlé živé odpočty (automaticky každých 45 s podle nastavení). Samotný balík GTFS jízdních řádů stáhnete v menu ⋮ nebo v Nastavení (případně na pozadí přes Wi-Fi)."
                    )
                }
            }

            item(key = "detail_section") {
                HelpSectionCard(
                    icon = Icons.Outlined.Route,
                    title = "3. Detail spoje a 5 následujících odjezdů"
                ) {
                    HelpBullet(
                        label = "Trasa spoje",
                        description = "Po klepnutí na jakýkoli odjezd zobrazíte vertikální časovou osu všech zastávek od výchozí stanice až na konečnou, včetně nástupiště a celkové doby jízdy."
                    )
                    HelpBullet(
                        label = "Následujících 5 spojů",
                        description = "Ve spodní části detailu najdete 5 nejbližších dalších odjezdů téže linky a směru. Klepnutím na některý z nich se plynule přepnete na jeho trasu bez hromadění historie – tlačítko Zpět vás vždy vrátí na tabuli."
                    )
                    HelpBullet(
                        label = "Noční spoje a „Zítra“",
                        description = "Pozdní noční spoje (v GTFS nad 24:00) se automaticky formátují na běžný 24h čas a spoje následujícího dne jsou přehledně označeny štítkem „Zítra“."
                    )
                }
            }

            item(key = "lines_section") {
                HelpSectionCard(
                    icon = Icons.Outlined.DirectionsBus,
                    title = "4. TITSA linky – mapy na celou obrazovku a body (T)"
                ) {
                    Text(
                        text = "Položka TITSA linky zobrazuje výhradně autobusovou síť ostrova (bez tramvajových linek). Klepnutím na schématický diagram ostrova nebo na mapu konkrétní linky se mapa otevře na celou obrazovku s podporou přiblížení prsty (pinch-to-zoom) a posouvání.",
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
                                    text = "Přestupní uzel (Transfer hub) – křížení více hlavních autobusových linek (např. Intercambiador Sta. Cruz, La Laguna, Tejina, Puerto de la Cruz, Costa Adeje).",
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
                                    text = "Běžná zastávka na trase (např. Tegueste, Valle de Guerra, Bajamar, Punta del Hidalgo).",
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
                    title = "Moje poloha a Demo režim"
                ) {
                    HelpBullet(
                        label = "3 nejbližší odjíždějící zastávky",
                        description = "Pokud se nacházíte na Tenerife, tlačítko Moje poloha zobrazí 3 nejbližší zastávky, odkud skutečně odjíždějí autobusy, včetně vzdálenosti a odhadu chůze."
                    )
                    HelpBullet(
                        label = "Kam se dostanete + Google Mapy",
                        description = "Po rozkliknutí zastávky uvidíte diagram dosažitelných tras, čísla linek a konečné zastávky. Tlačítko Trasa pěšky otevře navigaci v Google Mapách (bez placených API)."
                    )
                    HelpBullet(
                        label = "Demo mimo ostrov Tenerife",
                        description = "Pokud jste mimo Tenerife (například v ČR), aplikace umožní spustit Demo, náhodně vybere místo na ostrově a předvede plnou funkčnost včetně pěší trasy."
                    )
                }
            }

            item(key = "favorites_controls_section") {
                HelpSectionCard(
                    icon = Icons.Outlined.Star,
                    title = "5. Oblíbené linky, Zpět a Ukončit"
                ) {
                    HelpBullet(
                        label = "Hvězdička ★ a filtr „Jen oblíbené“",
                        description = "Klepnutím na hvězdičku u spoje nebo v jeho detailu uložíte linku mezi oblíbené. Zapnutím filtru „Jen oblíbené“ na tabuli zobrazíte jen své vybrané linky (lze kombinovat s textovým hledáním)."
                    )
                    HelpBullet(
                        label = "Tlačítko ← Zpět",
                        description = "V horní liště odjezdové tabule vás vrátí na úvodní obrazovku vyhledávání bez zvolené stanice, odkud můžete ihned vyhledat jiný cíl."
                    )
                    HelpBullet(
                        label = "Tlačítko Ukončit",
                        description = "V menu ⋮ v pravém horním rohu korektně ukončí běh aplikace a uvolní systémové prostředky."
                    )
                }
            }

            item(key = "timezone_version_section") {
                HelpSectionCard(
                    icon = Icons.Outlined.Public,
                    title = "6. Časové pásmo Atlantic/Canary a o aplikaci"
                ) {
                    HelpBullet(
                        label = "Kanárský čas",
                        description = "Veškeré plánované časy GTFS i živé předpokládané odjezdy se vždy zobrazují v časovém pásmu Kanárských ostrovů (Atlantic/Canary, o 1 hodinu méně než v ČR), i když jste ještě v České republice."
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
                            text = "Doprava Tenerife • Verze 1.3.0 • Otevřený projekt bez placených API",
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
