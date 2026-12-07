# Plan: Brutus vollständig nach Material 3 Expressive

Stand 2026-12-06, Basis v2.6.0. Bestandsaufnahme per Code-Durchsicht (`app/src/main/java`), noch nicht am Gerät gesehen.

## Was schon stimmt

- `ShortNavigationBar` (M3E-Leiste) in `HomeScreen`, Tab-Wechsel mit `motionScheme`-Federn und Reduced-Motion-Weiche.
- `ButtonGroup` mit `animateWidth` (Timer, Stoppuhr), `CircularWavyProgressIndicator`, `LoadingIndicator` (QR).
- Bewegung fast überall aus `MaterialTheme.motionScheme`; nur 4 `tween`, alle dekorativ oder bewusst linear.
- Edge-to-edge in allen Activities, Schrift- und Formskala im Theme (`Type.kt`, `Shape.kt`).
- Seit heute: tippbare Felder im Timer (s. Phase 0).

## Lücken (gemessen)

| Befund | Anzahl | Wo |
|---|---|---|
| Feste `fontSize` außerhalb von `Type.kt` | 25 | Sunrise (4), UltraHardcoreTask (5), Timer (5), WorldClock (3), Alarm/Challenges (6), Stoppuhr (1), TimerInput (1) |
| Eigene `RoundedCornerShape` statt Formskala | 22 | SwipeToSnooze (4), QR (3), UltraHardcoreTask (3), je 2 in WorldClock, AlarmListParts, AlarmEditDialog, AlarmScreen, Step, Math |
| Wecker-`TimePicker` ohne Umschalter auf Tastatureingabe | 1 | `AlarmEditDialog` — M3 verlangt den Wechsel Uhr ↔ `TimeInput` |
| Standard-FAB mit handgebautem Eckenmorph | 1 | `AddAlarmFab` |
| Klassische `TopAppBar` | 1 | `SettingsScreen` |
| Kein Predictive Back (`enableOnBackInvokedCallback`) | — | Manifest |
| Einstellungen als lose Karten statt gruppierter Liste | — | `SettingsScreen` |
| Generische Bedienhilfen („Mehr“/„Weniger“) | 3 | `AlarmEditControls`, `AlarmListScreen` |

## Phasen

Jede Phase ist ein eigener Commit/Release-Schritt, Tests bleiben grün, Bildschirmfotos nach jeder Phase neu (`docs/screenshots/SHOTLIST.md`).

### Phase 0 — Zahleneingabe (erledigt im Arbeitsbaum)
- Timer: Stunden/Minuten/Sekunden antippbar, Zahlentastatur, Wert markiert (Tippen ersetzt), zwei Ziffern springen weiter, Werte begrenzt; Felder im M3-`TimeInput`-Stil (gefüllt, fokussiert `primaryContainer`), Stepper als `FilledTonalIconButton`, sprechende Bedienhilfen („Stunden erhöhen“). Start-Knopf bleibt über der Tastatur (`imePadding`, Insets im `NavHost` verbraucht).
- Wecker-Zeitwahl: Umschalter Zifferblatt ↔ Tastatur (`TimeInput`, gleicher State), erledigt 2026-12-06.

### Erledigt am 2026-12-06 (Vollständigkeitsprüfung)
- **Vorhören endet von selbst** (`SoundPreviewPlayer.audition`, 8 s) und stoppt beim Verlassen von Tab/Sheet und im Hintergrund (`StopWhenHidden`); Lautstärketasten regeln in der App den Wecker-Kanal; ein Testalarm endet, sobald er nicht mehr zu sehen ist. Echtes Klingeln (Timer, Sunrise, Wecker) bleibt unverändert.
- **QR ohne Kamera sperrte ein:** Recht wird jetzt beim Einschalten von QR im Editor angefragt (mit Hinweis, falls abgelehnt); beim Klingeln ohne Kamera oder bei Kamerafehler gibt es „Kamera erlauben“ und „Stattdessen Rechenaufgaben lösen“ (gleiche Anzahl/Schwierigkeit) statt einer Endlos-Ladeanzeige.
- README: zwei unwahre Aussagen berichtigt (Schrittzahl nicht einstellbar; Hardcore-Test hält die Lautstärke auf Maximum).

### Offen aus der Prüfung
- ~~Timer-Klingeln ohne Zeitlimit~~ erledigt 2026-12-06: verstummt nach 10 Min. mit Hinweis, Lautstärketaste stoppt es in der App. Außerhalb der App (Bildschirm aus) bräuchte das eine MediaSession — nicht gebaut.
- Lint stürzt im Compose-Detector `ComposableFlowOperatorDetector` an `AlarmActivity.kt` ab — schon auf v2.6.0, nicht durch diese Änderungen; abschalten wie `NullSafeMutableLiveData` oder Lint-Version anheben.

### Phase 1 — Typo und Formen nur noch aus dem Theme (erledigt 2026-12-07)
- Umgesetzt: acht benannte Ziffern-Rollen in `Type.kt` (`sunriseClock`, `alarmClock`, `stepCounter`, `shakeCounter`, `stopwatchReadout`, `timerReadout`, `timerField`, `mathProblem`), alle übrigen Größen auf M3-Rollen; feste Ecken auf `MaterialTheme.shapes`/`CircleShape`. Berechnete Ecken (Press-Morphs, Pillen aus gemessener Höhe) bleiben. `ThemeTokensTest` wacht, zwei Mutationen gefangen. Leichte Größenänderungen: UHC-Überschrift 28→24 sp, Sunrise-Knopf 17→16, Timer-Start 18→16, Schließen-Knopf 18→20, Swipe-Hinweis 15→14, Weltuhr-Suche 28→Pille, QR-Rahmen 28→32 dp.
- Alle 25 `fontSize` durch Rollen ersetzen; große Ziffern (Timer, Stoppuhr, Alarm, Challenges) bekommen eigene benannte Stile in `Type.kt` (z. B. `displayClock`, `displayChallenge`) statt `.copy(fontSize=…)`.
- Alle 22 `RoundedCornerShape` auf `MaterialTheme.shapes` bzw. M3E-Formen (`MaterialShapes`) umstellen; gepinnt durch einen Test, der `fontSize = <Zahl>.sp` und `RoundedCornerShape` außerhalb von `ui/theme/` verbietet.

### Phase 2 — Expressive Komponenten (teilweise erledigt 2026-12-07)
- Erledigt: `MediumFloatingActionButton` statt handgebautem Eckenmorph; Einstellungen mit `LargeFlexibleTopAppBar` (klappt beim Scrollen ein); alle Schalter über `BrutusSwitch` mit Haken im Daumen (Test verbietet nackte `Switch`).
- Erledigt: Einstellungen als gruppierte Segment-Liste (je Zeile ein Segment, 2 dp Abstand, außen große, innen kleine Ecken, Hinweis als Fußtext); Weckerkarten wechseln beim Ein-/Ausschalten die Form (`MorphShape` zwischen `shapes.large` und `extraLarge`, Feder aus dem Motion-Scheme, bei reduzierter Bewegung sofort).
- Bewusst nicht: Connected-Button-Groups für Timer-Schnellwahl (6 Aktionen) und Klangwahl (über 5 Optionen) — M3 sieht verbundene Gruppen für 2–5 Optionen vor, dort bleiben Chips richtig.
- FAB → `MediumFloatingActionButton` (Morph kommt vom Komponenten-Zustand, nicht von Hand); prüfen, ob „Neuer Wecker / Aus Vorlage“ als `FloatingActionButtonMenu` sinnvoll ist.
- Einstellungen: `LargeFlexibleTopAppBar` mit Einklappen beim Scrollen; Einträge als gruppierte Liste (Segmente mit oben/unten gerundeten Ecken, M3E-Listenstil).
- Schalter mit Daumen-Icon (Haken) wo es eine Ein/Aus-Aussage ist.
- Timer-Schnellwahl und Klangwahl: `FilterChip`/`AssistChip` prüfen gegen M3E `ToggleButton`-Gruppen (Connected Button Group) — eine Auswahl aus wenigen Optionen ist dort der vorgesehene Baustein.
- Wecker-Karten: Formwechsel beim Aktivieren (M3E-Shape-Morph) statt nur Farbe.

### Phase 3 — Systemverhalten nach Android-Richtlinien
- Erledigt 2026-12-07: Predictive Back an (`enableOnBackInvokedCallback`). Der Weckbildschirm blockiert Zurück jetzt über einen Dispatcher-Callback — der alte `onBackPressed`-Override wäre unter Predictive Back übersprungen worden (`AlarmActivityBackTest`, Gegenprobe gefangen).
- Predictive Back einschalten (`android:enableOnBackInvokedCallback="true"`), Sheets und Einstellungen mit `PredictiveBackHandler`-Animation; Weckbildschirm bewusst ausnehmen (Zurück darf dort nichts tun).
- Tastatur-Insets überall prüfen (Wecker-Name im Sheet, Mitteilung, Weltuhr-Suche).
- Große Bildschirme/Landscape: `NavigationRail` bzw. `WindowSizeClass`-Layout für Tablets und Foldables.
- Bedienhilfen: erledigt 2026-12-07 — die drei generischen Labels ersetzt („Anzahl Rechenaufgaben erhöhen“, „Weitere Optionen“), alle `contentDescription = null` geprüft (stehen neben sichtbarem Text). Offen: Touch-Ziele ≥ 48 dp am Gerät messen, Schriftgröße 200 % ohne Abschneiden.
- Optional: Dynamic Color als Standard anbieten (heute Opt-in) — Markenrot bleibt Rückfall.

### Phase 4 — Abnahme
- Jeder Bildschirm hell/dunkel/dynamisch, 360 dp und Tablet, Schrift 100/200 %, TalkBack-Durchlauf, „Animationen entfernen“.
- README/CHANGELOG (de+en), Screenshots, Produktseite.

## Offene Entscheidungen
1. Dynamic Color als Standard oder weiter Opt-in?
2. Tablet-Layout jetzt oder später?
3. Weckbildschirm/Challenges: dürfen sie M3E-Formen bekommen, oder bleibt die bewusst „brutale“ Optik dort Identität?

## Voraussetzung zum Prüfen
Kein Gerätetest möglich, solange der Mac nur ~5 GB frei hat: der Emulator braucht 7,3 GB für einen frischen AVD. Getestet wird nur auf einem eigenen AVD (`brutus-test`, Port 5580), nie auf dem verbundenen Handy.
