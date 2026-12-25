# Arkitektur – Gielinor Goals

Referens för utvecklare och agenter. Skriv "se ARCHITECTURE.md" i prompts i stället för att
återberätta pluginet. Uppdatera filen i samma gren som ändrar det som beskrivs här.

Rotpaket: `com.gielinorgoals` (Java 11, inga beroenden utöver `runelite-client`).

## 1. Paket

| Paket | Ansvar |
|---|---|
| *(rot)* | `GielinorGoalsPlugin` (events, trådbyten, livscykel), `GoalManager` (laddad profil, ändringar, utvärdering, sparning), `GielinorGoalsConfig`, `PopupLevel`, `PinnedDisplay`, `CompletionSound`, `ProfileGuard`, `ReadyGoalsSource`. |
| `model` | Ren domänmodell utan Swing/klient: `Goal`, `GoalTree` (DAG), kravtyperna, `GoalEvaluator`, `GoalProgress`, `ActivityCounters`, `DropSource`/`DryMeter`, `ReadyGoals` + `RequirementCheck`, `NextGoals`, `CompletedLog`, `GameData`, `PinnedGoals`. |
| `tracking` | Läser spelet på klienttråden: `SkillTracker`, `ItemTracker` (med `DepositBox`, `CargoHold`, `PlankSack`, `CheckedStorages`, `StorageFills` och `StorageType`), `AchievementTracker` (quests, diaries, CA), `CollectionLogTracker` (med reglerna i `CollectionLogReader` och loggens uppbyggnad i `CollectionLogCatalog`/`CollectionLogStructure`), `KillCountMessages` (chatt), `HiscoreFetcher`, `InitialSync`, `AccountStatus`, `MilestoneTracker` (kontots milstolpar till äventyrsdagboken). Bygger `GameSnapshot`. |
| `persistence` | `GoalSerializer` (Gson, `RequirementAdapter` för kravens typfält), `SchemaMigrator`, `LoadResult`, `ContainerCache` (cachad bank/seed vault), `CollectionLogCache`, `Journal` + `JournalStore` (äventyrsdagboken). |
| `template` | Templates: genererade klasser, handplockade JSON-filer (`JsonTemplate`), `TemplateCatalog`, `TemplatePlanner`/`TemplateBuilder`, `TemplateInserter`, `TemplateUpdates`, `TemplateKeys`, `CustomTemplates`, `TemplateExport`, `ShareCodec`, `ImportValidator`, quest-databasen, `QuestReadiness`. |
| `ui` | Swing på EDT: `GielinorGoalsPanel`, `GoalRow`, dialoger (edit, template, import, dela, uppdatera, länka), `ReadyTab`/`ReadyRow`, `CompletedTab`, listbehållaren `ViewportWidthPanel` och radbrytande `WrappingLabel` (D48), radernas progressbar `RowProgressBar`, overlays (`NextGoalOverlay`, `GoalCompletedOverlay`, `PinnedGoalsOverlay`), fästa mål (`PinnedRows`, `PinnedGoalsDisplay`, `PinnedGoalInfoBoxes`), notiskedjan, dra och släpp (`RowDragController`, `DragHandle`, `DropPlacement`), kartfönstret (`GoalMapWindow`, `GoalMapCanvas`, `GoalMapDetails`), dagboksfönstret (`JournalWindow`, `JournalPanel`, `JournalList`). |
| `journal` | Äventyrsdagbokens text utan Swing: `JournalDays` (parar ihop milstolpar och mål per dag), `JournalWriter` (meningsmallarna), `JournalView` (oföränderlig kopia till UI:t). |
| `map` | Kartans modell utan Swing: `MapGraph`, `MapView` (omfång och utfällning), `LayeredLayout` (förenklad Sugiyama), `MapLayout`, `MapLayoutCache`. |

Utanför pluginet: `scripts/measure_tokens.py` uppskattar hur många tokens Plugin Hubs granskningsbot räknar för
`src/main/java` (utan kommentarer). Det körs före varje release och hamnar aldrig i bygget. Under 200 000 är ett
krav för release (D49).

**Kodstil i `src/main/java`** (D49): wildcard-importer, K&R-klamrar och Lombok för getters, setters och konstruktorer
som bara tilldelar fält. Testerna har klamrar på egen rad och uttryckliga importer.

**Gemensamma byggstenar**, att använda i stället för att skriva samma sak igen:
- `template/GeneratedTemplate`: basklass för templates som byggs i Java (uppgifter och parametrar).
- `template/TemplateResources`: läser pluginets egna JSON-filer via klassladdaren; en fil som saknas eller är trasig
  loggas och ger null.
- `ui/Dialogs`: meddelanderutor, radbruten text och lyssnare på textfält. `ui/TemplateDetailsForm`: namn, beskrivning
  och taggar för en egen template.
- `ui/SavedBoundsWindow`: basklass för egna fönster (kartan och dagboken) som minns plats och storlek.
- `ui/GoalIcons`: kravets ikon bestäms på ett ställe. `ui/KillCountIcons` tar bossarnas ikoner ur RuneLites
  `HiscoreSkill`.

## 2. Datamodell

### Målgrafen
- `GoalTree` är en **DAG**: varje `Goal` lagras en gång (id → mål) med en ordnad `childIds`-lista.
  Rötterna är en egen ordnad lista `rootIds`. Ett delmål kan alltså ha flera föräldrar.
- Flyttoperationer (upp/ner, indrag/utdrag, dra) gäller kopplingen under **en** förälder
  (`parentId == null` = rotlistan). Inte trådsäker, bara EDT.
- Ordningen är prioritet: `ReadyGoals` går igenom rötterna och delmålen djupet först. Ett delat mål
  nås via sin första förälder.

### `Goal`-fält (urval)
`id`, `title`, `note`, `completed`, `completedAt`, `completedAtApprox` (≈-datum), `createdAt`,
`expanded`, `aggregate`, `requirement`, `childIds`, `icon` (för mål utan krav), `wikiPage`,
`doneWhen` + `doneWhenAll`, `dropSource` + `obtainedAtKc`, samt template-fälten `templateId`,
`templateParams`, `templateChoices`, `templateVersion`, `templateIgnoredKeys`, `templateNodeKey`.

### Kravtyper (`RequirementType`, namnen sparas i JSON och får aldrig bytas utan migrering)
| Typ | Klass | Källa |
|---|---|---|
| `SKILL` | `SkillRequirement` | nivå eller XP; läget `XP_GAIN` mäter vinst från `startXp` |
| `ITEM` | `ItemRequirement` | inventory, equipment, bank, seed vault, rune pouch, plank sack, lastrummet ombord (D21), förvaringar efter Check (D22); `includeVariants`, `countsAlso` (t.ex. crystal armour räknas mot seeds) |
| `QUEST` | `QuestRequirement` | quest-status |
| `DIARY` | `DiaryRequirement` | diary-varbits (område + nivå) |
| `COMBAT_ACHIEVEMENT` | `CombatAchievementRequirement` | CA-flaggor |
| `TOTAL_LEVEL`, `COMBAT_LEVEL`, `QUEST_POINTS` | respektive klass | kontonivåer |
| `KILL_COUNT` | `KillCountRequirement` | räknare, aktivitetstyp `HISCORE`, `NPC` eller manuell |
| `POINTS` | `PointsRequirement` | varbit/varp via `PointsActivity` (Slayer, Tithe Farm, Giants' Foundry, Tempoross, Soul Wars, NMZ …) |
| `COLLECTION_LOG_ITEM` | `CollectionLogItemRequirement` | föremålet finns i collection loggen (D24) |
| `COLLECTION_LOG_COUNT` | `CollectionLogCountRequirement` | spelets räknare för loggade föremål |

Mål utan krav är manuella (bockas av för hand).

### Utvärdering (`GoalEvaluator`)
- Räknar progress för alla automatiska mål och bockar av de som nått målet. **Spärrat**: ett
  klart mål avmarkeras aldrig automatiskt. Undantag: tas en manuell bock bort öppnas räknarmål
  ovanför (aggregat utan eget krav och utan `doneWhen`) igen om inte alla deras delmål längre är klara,
  utom när det avmarkerade målets krav redan är uppfyllt i spelet (D14).
- **Aggregat** (`aggregate = true`) visar "X av Y" direkta delmål; ett aggregat utan eget krav
  klaras när alla direkta delmål är klara. Barn räknas före föräldrar.
- **`doneWhen`**: lista med template-nycklar; målet klaras när något (eller alla, om
  `doneWhenAll`) av målen med de nycklarna är klart, t.ex. lägre defenders när dragon defendern finns.
- Aggregat och `doneWhen` itereras tills inget ändras, så kedjor klaras i samma utvärdering.

### Collection log (D24–D27)
`CollectionLogCatalog` läser flikar, sidor och föremål ur spelets cache (enum 2102 → struct-params
682/683 → 689/690). Vissa föremål har ett annat id i sidlistan än det loggen visar (enum 3721), och
farmer's outfit har kvinnliga varianter (enum 2108); allt räknas om till loggens eget id.

`CollectionLogTracker` lyssnar på fem källor och lämnar dem till `CollectionLogReader`:

| Källa | Ger |
|---|---|
| container 620 (`COLLECTION_TRANSMIT`) | föremål på sidan som visas; det som finns där är loggat |
| script 4100, körs av spelet per föremål vid **Search** | alla loggade föremål |
| varp `COLLECTION_COUNT` | antalet; 0 = inte skickat |
| varps `COLLECTION_OVERVIEW_LAST_ITEM0–11` | senaste föremål med item-id |
| chattrad och popup | nytt föremål, på namn och bara om namnet är entydigt |

- **Okänt ≠ saknas:** `isCollectionLogged` ger null tills föremålet är sett eller en sida det står på
  är läst. En sida räknas som läst bara om containern inte har föremål från en annan sida. Har lika många
  föremål lästs som räknaren visar är resten också kända som saknade.
- **Någon annans logg:** uppgifter väntar `COMMIT_TICKS` tick och kastas om varbit
  `COLLECTION_POH_HOST_BOOK_OPEN` är satt. Varps tas ur eventet, inte ur klientens gamla värden.
- **Nytt eller bara läst:** `Requirement.isLive` avgör om målet annonseras eller bockas av tyst (D26).
- `Requirement.unknownHint` är tipset som panelen (Active och Ready), kartan och fästa mål visar när progressen
  är okänd. Raderna i Active och Ready får det och Check-tipsen från `UiText.readHintsHtml`.

### Möjliga mål (`ReadyGoals`, D30–D35)
Den enda regeln för "vad kan jag göra nu": ej klart, inget rent räknarmål och inga ej klara delmål.
`QuestReadiness` ger en `RequirementCheck` för quest-mål ur `QuestRequirementsDb` och spelläget
(`MET`, `UNVERIFIED`, `STARTED` = påbörjat men något saknas, `BLOCKED`; andra måltyper `NOT_APPLICABLE`). Blockerade hamnar i `getBlocked()`.
`ReadyGoalsSource.get()` cachar urvalet per `revision` och spelläge och används av fliken Ready,
overlayn (`NextGoals.view`) och kartan (`NextGoals.selectGoals`). Skriv aldrig en egen variant av
regeln. `WatchedAchievements` bevakar de direkta förkraven till ej klara quest-mål.

`ReadyTab` bygger en lista av rubriker och `ReadyRow.Model`, jämför med den förra och byter bara ut
det som skiljer; progressen uppdateras på plats med `ReadyRow.update()`.

### Räknare (`ActivityCounters`)
Per profil, nycklade på `KillCountRequirement.counterKey()`, med källa och tid. Flera mål läser
samma räknare. Regler:
- **chatt** (spelets KC-meddelanden): absolut, vinner alltid;
- **hiscores**: används bara om inget värde finns eller om de är högre;
- **loot** (`NpcLootReceived`): +1; räknas bara för NPC:er som något mål följer (alltså från att målet finns);
- **manuellt**: "Set value…" och justeringar.

Mål som klaras av ett hiscore-värde får alltid ≈-datum; chatt och loot ger exakt datum utanför synkfönstret.

### Äventyrsdagboken (D36–D40, D42–D43)
`Milestone` är något kontot klarat, även utan mål, med en
nyckel i samma form som `TemplateKeys` (plus `catier:HARD`). `KnownProgress` är senast kända läge.

| Milstolpe | Källa | Läses |
|---|---|---|
| quest, miniquest | quest-status (script 4029), utom RFD:s delar | alla ej klara en gång efter inloggning (40 per tick), sedan när `QUESTS_COMPLETED_COUNT` eller `MINIQUESTS_COMPLETED_COUNT` ändras, och igen efter 2 och 5 tick |
| diary | varbits i `DiaryArea` | när någon av dem ändras |
| CA-nivå | `CA_TIER_STATUS_*` ≠ 0 | när någon av dem ändras |
| skillnivå 50, 60, 70, 80, 90, 99 | XP | när XP ändras |
| loggföremål | `CollectionLogSnapshot` | när den ändras |

`MilestoneTracker` (klienttråden) laddar profilens dagbok, väntar 17 tick på att spelet ska skicka allt och jämför sedan:
- **Känt ej klart → klart** är en milstolpe. **Okänt → klart** sparas bara som läge. Undantag: ett loggföremål som
  spelet meddelade medan man spelade (D26).
- Första jämförelsen efter inloggning, världsbyte eller profilbyte ger `discovered`: tiden säger när det märktes,
  inte när det hände. Senare ändringar får sin riktiga tid.
- **Stats** godtas bara när alla skills är rimliga (`isPlausible`), och aldrig i Last Man Standing (`BR_INGAME`). En för hög
  känd nivå rättas efter tre inloggningar i rad (D39).

`MilestoneTracker` lämnar en `JournalView` när profilen laddats och när en milstolpe tillkommit; pluginet tar över den på
EDT. Fönstret läser bara den och målträdet och sparar aldrig milstolpar. `JournalPanel` räknar om dagarna när
`GoalManager.revision` eller kopian ändrats, och skriver text bara för månaden som visas. `JournalList` byter bara ut dagar
som ändrats och håller kvar läspositionen.

`JournalDays` ger varje händelse en nyckel och en `Timing`: `EXACT`, `AWAY` (upptäckt milstolpe), `FOUND` (mål med ≈-datum) eller
`UNDATED`. Har flera samma nyckel vinner den säkraste tiden. `JournalWriter` väljer mall ur datum, meningstyp och första
händelsens nyckel. **Ändras mallarnas antal eller ordning får gamla dagar ny text.**

### Fästa mål (`PinnedGoals`, D20)
Ordnad lista med mål-id:n per profil, högst `PinnedGoals.MAX` (5), sparad som `pinnedIds` i
målfilen. `GoalManager.pin/unpin/movePin` ändrar den; klara mål går inte att fästa. Vid varje
sparning lossas mål som inte längre finns, och klara mål om config `unpinCompleted` är på
(`GoalManager.setUnpinCompleted`, ska sättas innan profilen laddas). Okända eller trasiga poster
i filen hoppas över vid läsning utan att filen räknas som korrupt.

Visning (`ui`): pluginet bygger `PinnedRow` med `PinnedRows` i `onGoalsChanged` (EDT, alltså bara när
målen eller progressen ändrats; item-mål via `ItemTracker` som vanligt). `PinnedGoalsDisplay` lägger
till ✓-pulsen och raden för ett klart mål som just lossats (`CELEBRATE_MS`), och skickar vidare
raderna bara när de ändrats. `PinnedIcons` hämtar ikonerna en gång. `PinnedGoalsOverlay` ritar
färdiga rader (layouten görs en gång per ny lista) och sätter högerklicksmenyn efter raden under
musen; `PinnedGoalInfoBoxes` visar dem som infoboxar. Config `pinnedDisplay` och `unpinCompleted`.

### Föremålsbilder
`GoalIcons` har en egen bildcache (512), eftersom RuneLites rymmer 128 och en loggsida kan ha 134
föremål. Nya bilder köas och hämtas tio åt gången, så att en stor sida inte hackar.

### Drop-källor och torrhetsmätare
`DropSource` på item-mål och collection log-mål (D29): NPC eller hiscore-aktivitet, `rate`, ev. `approximate` + `approximateNote`.
`DryMeter` räknar om till antal drops och visar hur torr man är. `obtainedAtKc` sparas när målet klaras.
UI:t använder `DryMeter.visibleSource`, som döljer mätaren för ett loggmål vars sida inte är läst.

## 3. Dataflöde och trådar

```
RuneLite-events (klienttråd)
  StatChanged / ItemContainerChanged / VarbitChanged / WidgetLoaded / ScriptPreFired
      → SkillTracker, ItemTracker, AchievementTracker, CollectionLogTracker (markerar ändrat)
  GameTick → trackers läser → GameSnapshot (xp, items, achievements, collection log)
      → SwingUtilities.invokeLater → GoalManager.updateGameData(profil, snapshot)   [EDT]
  GameTick → MilestoneTracker → JournalStore (klienttråden), och JournalView → invokeLater → JournalWindow [EDT]
  ChatMessage → även ItemTracker (svar på Check) och CollectionLogTracker (nytt föremål)
  ChatMessage → KillCountMessages → invokeLater → GoalManager.recordChatCount       [EDT]
  NpcLootReceived → invokeLater → GoalManager.recordNpcKill                         [EDT]
  HiscoreFetcher.request (klienttråd) → HiscoreClient async på OkHttp
      → resultat till GoalManager.recordHiscores på EDT

GoalManager (EDT): GoalEvaluator → GoalProgress per mål → spara → listener
  → onGoalsChanged: panel.rebuild(), kartfönstret, NextGoalOverlay-vyn, fästa mål (PinnedRows)
  → completionListener: GoalCompletionNotifier → NotificationQueue → GoalCompletedOverlay
      (ritas på klienttråden; ljud via clientThread.invokeLater(client::playSoundEffect))
      Rotmål går först i kön och har ljudet en sekund senare; rotmål med delmål ritas större (D51)
```

- **Klienttråden** läser all speldata. `AchievementTracker` läser bara bevakade mål, på nästa tick;
  quests (script per quest) högst var femte tick.
- **EDT** äger `GoalManager`, `GoalTree`, `ActivityCounters`, `CustomTemplates` och all UI.
- **OkHttp** bara för hiscores (cooldown 10 min efter login, 30 s efter nytt KC-mål; config
  `fetchHiscores`).
- Profilen fångas på klienttråden med datan; `GoalManager` ignorerar data från en annan profil än den
  laddade. Dialoger fångar profilen med `ProfileGuard` och kastar resultatet vid profilbyte.
- `InitialSync`: ett tidsfönster efter inloggning, världsbyte, återanslutning, profilbyte eller påslag.
  Mål som klaras då får ingen popup och ≈-datum. En vanlig regionladdning (`LOADING` → `LOGGED_IN`)
  startar inget fönster. Fönstret startar också när lastrummet börjar räknas (D21). `CompletionWatcher`
  gör att kartan inte pulserar vid första uppdateringen eller profilbyte.
- **Deposit box** (`DepositBox`): ändras inventory/equipment medan interfacet `BankDepositbox` är öppet
  jämförs summan av båda per tick, och det som minskat läggs till i bankcachen. Ett ticks marginal
  efter stängning. När banken öppnas ersätts cachen av det riktiga innehållet.
- **Lastrum** (`CargoHold`): läses vid nästa tick när containern eller varbitarna
  `SAILING_PLAYER_IS_ON_PLAYER_BOAT` (ombord) och `SAILING_BOAT_SPAWNED` (båt 1–5) ändras, och bara
  om båtens `WorldEntity` är spelarens egen. Kapsejsar båten ignoreras innehållet tills containern
  uppdateras. Cachas aldrig.
- **Plank sack** (`PlankSack`): ett antal per planksort i varbits, läses som rune pouchen (D23).
- **Förvaringar efter Check** (`CheckedStorages`, typerna i `StorageType`, D22): svaret på Check läses ur chatten
  (coal bag, herb sack, gem-förvaringarna) eller textrutan `Objectbox` (fish barrel, log basket), som läses en gång vid
  nästa tick. Innehållet sparas aldrig. `CheckedStorages.addTo` gör slutsumman (D44): det som ökat i bank,
  seed vault eller lastrum, eller i inventory inom tre tick efter ett okänt klick, dras av från förvaringarna,
  så att inget räknas två gånger. Annan ökning i inventory är vanlig insamling. `StorageFills` avgör vad
  spelaren själv flyttat dit med Fill eller Use; det förs över till innehållet. En öppen förvaring med känt
  innehåll får +1 per fångstmeddelande med XP i insamlingsskillen (`StorageType.getGatheringSkill`), om
  föremålet inte dykt upp någon annanstans samma tick eller nästa. Vilka förvaringar som är kända följer med i
  `GameSnapshot.Items` och styr tipset om Check (`UiText.readHintsHtml`).
  Gem-förvaringarna är tre typer (D50): `GEM_BAG`, `GEM_POUCH` (pouch, satchel, tote) och `GEM_SACK`. Svaret på Check
  läses rad för rad och gäller först när alla sorter kommit. Okända meddelanden medan svaret väntas loggas med
  `log.debug`.
- Template-bygget (quest-kedjor m.m.) kan köras asynkront; resultatet sätts in på EDT.

## 4. Persistens

All lagring går via `ConfigManager`, grupp `gielinorgoals` (`GielinorGoalsConfig.GROUP`).

| Nyckel | Nivå | Innehåll |
|---|---|---|
| `goals` | RS-profil | mål, `rootIds`, `counters`, `pinnedIds`, `schemaVersion` |
| `goalsCorruptBackup` | RS-profil | rådata som inte gick att läsa (sparas innan något skrivs över) |
| `goalsBackupBeforeV<N>` | RS-profil | rådata före migrering till version N |
| `bankCache`, `seedVaultCache` | RS-profil | `ContainerCache` (skrivs av `ItemTracker` på klienttråden); `savedAt` = 0 betyder att banken aldrig öppnats, bara fått saker via deposit box |
| `collectionLogCache` | RS-profil | `CollectionLogCache`: lästa föremål, lästa sidor och räknaren (skrivs av `CollectionLogTracker`) |
| `adventureJournal` | RS-profil | `Journal` med egen `version` (1): milstolpar och senast kända läge (skrivs av `MilestoneTracker`) |
| `adventureJournalCorruptBackup` | RS-profil | rådata från en dagbok som inte gick att läsa |
| `customTemplates` (+ `customTemplatesCorrupt`) | global | egna templates, samma format som handplockade |
| `mapWindowBounds`, `journalWindowBounds` m.fl. | global | dolda config-poster för fönstren |

En fil med **högre** schemaversion än pluginet känner till laddas skrivskyddad i stället för att
sparas över (därför höjs versionen även för rena fälttillägg). Detsamma gäller dagboken, som har en egen version
(`Journal.CURRENT_VERSION`) och inte påverkar målfilens.

### Schemaversioner (`SchemaMigrator.CURRENT_VERSION = 18`)
| V | Tillägg |
|---|---|
| 1 | manuella mål |
| 2 | fältet `requirement` |
| 3 | kravtypen `ITEM` |
| 4 | `QUEST`, `DIARY`, `COMBAT_ACHIEVEMENT` |
| 5 | skill-läget `XP_GAIN` + `startXp` |
| 6 | `createdAt`, `completedAtApprox` |
| 7 | **strukturell**: nästlade `children` → platt lista med `childIds` + `rootIds` (`v6ToV7`) |
| 8 | `TOTAL_LEVEL`, `COMBAT_LEVEL`, `QUEST_POINTS` |
| 9 | `KILL_COUNT` + sektionen `counters` |
| 10 | `templateId`, `templateParams`, `templateIgnoredKeys`, `templateNodeKey`, `wikiPage` |
| 11 | `dropSource`, `obtainedAtKc`, `icon`, `doneWhen` |
| 12 | `templateChoices` |
| 13 | `POINTS` + `templateVersion` |
| 14 | `countsAlso` på item-krav |
| 15 | `doneWhenAll` |
| 16 | `approximate`, `approximateNote` på drop-källor |
| 17 | sektionen `pinnedIds` (fästa mål, högst 5) |
| 18 | `COLLECTION_LOG_ITEM`, `COLLECTION_LOG_COUNT` |

### Lägga till en migrering
1. Höj `CURRENT_VERSION` och lägg en rad i versionshistoriken i `SchemaMigrator`.
2. Registrera steget från föregående version: `Map.entry(N-1, SchemaMigrator::noStructuralChange)`
   eller en egen `vXToVY` om datan ska skrivas om.
3. Lägg till en fixtur och test i `MigrationFixturesTest`/`SchemaMigratorTest` (gammal JSON → ny).
4. Uppdatera tabellen ovan.

## 5. Template-systemet

### Typer
- **Genererade** (Java-klasser, `GeneratedTemplate`): Quest cape (`QuestCapeExclusions` tar bort
  miniquests), Achievement diary cape, Max cape, Base level, Skill ladder, Total level, Combat level,
  Combat achievements, Quest series, Diary tier, Diary rewards, Barrows, Collection log page, Collection log slots. Bygger på
  `quest-requirements.json` (`QuestRequirementsDb`, `QuestChains`) och `diary-rewards.json`.
- **Collection log page** (`CollectionLogPageTemplate`, D28) läser sidorna via `CollectionLogSource`, som
  `CollectionLogCatalog` fyller vid inloggning. `CollectionLogActivities` kopplar sidnamn till
  hiscore-aktiviteter ur `collection-log-activities.json` (namn i `HiscoreSkill`, kontrollerade av
  `CollectionLogActivitiesTest`) och hämtar drop rates ur katalogens övriga templates.
- **Handplockade** (`resources/com/gielinorgoals/template/handpicked/*.json`, listade i `index.json`):
  unlocks, utrustning, outfits, capes, raids och **paket** (`package-*.json`) som bara består av
  referenser. Katalogen sorterar genererade före handplockade.
- **Egna** (`CustomTemplates`, id-prefix `custom:`): sparade från ett mål via `TemplateExport`, lagras globalt.

### JSON-format (`JsonTemplate`)
Filnivå: `formatVersion` (formatets version, saknas = 1), `id` (annars filnamnet), `version`
(innehållsversion, höjs vid ändring), `name`, `description`, `category` (se `TemplateCategories`),
`tags`, `expandQuestChains`, `verifiedBy`, `verifiedAt`, parametrar och rotnoden.

Nod: valfri `title`, `note`, `wikiPage`, `aggregate`, `icon`, `doneWhen`/`doneWhenAll`,
`replaces`, högst **ett** krav och `children`. Krav:
```
{"quest": "RECIPE_FOR_DISASTER"}               (+ "expandChain": false)
{"skill": "COOKING", "level": 70}              (egna templates även "xp")
{"questPoints": 175} {"totalLevel": 1500} {"combatLevel": 100}
{"diary": {"area": "VARROCK", "tier": "HARD"}}
{"item": {"id": 7462, "name": "Barrows gloves", "quantity": 1, "includeVariants": true}}
         (+ "dropSource": {"npc"|"hiscore": …, "rate": 500, "approximate": true, "approximateNote": "…"})
{"killCount": {"hiscore": "ZULRAH" | "npc": "Lizardman shaman" | "manual": "…", "count": 100}}
{"points": {"activity": "SLAYER", "count": 750}}
{"combatAchievement": {"id": 12, "name": "Noxious Foe", "tier": "Easy"}}
{"collectionLogItem": {"id": 12922, "name": "Tanzanite fang"}}   (+ "dropSource" som för item)
{"collectionLogCount": 500}
```
Ikon för noder utan krav: `{"item": id}`, `{"activity": "THE_HUEYCOATL"}` eller `{"sideIcon": "QUEST"}`.

Delade noder och referenser:
- `"id": "n1"` + en annan nod `{"ref": "n1"}` = samma delmål under flera föräldrar (egna templates och export).
- `{"template": "fire-cape"}` eller `{"template": "base-level", "params": {"level": 70}}` = den
  refererade templatens hela träd insatt där. Bara inbyggda templates. Samma template med samma
  värden blir en delad nod. Katalogen kontrollerar att id:n finns och att det inte finns cykler.

En trasig fil ger ingen template alls, aldrig en halv.

### Nycklar, dubblettkoppling och uppdateringar
- `TemplateKeys` härleder en stabil nyckel ur kravet (`quest:117`, `skill:ATTACK:70`, `item:7462`,
  `kc:manual:slayer points:750`, `clog:12922`, `clogcount:500`); noder utan krav får en nyckel av titeln. Sparas som
  `templateNodeKey`; formatet får inte ändras utan migrering.
- `TemplateInserter`: roten blir ett nytt rotmål; för varje delmål med krav letas ett befintligt
  mål med exakt samma krav och kopplas in i stället för en dubblett (det behåller sina egna delmål).
- `TemplateUpdates` ("Update from template"): bygger om med sparade parametrar, jämför nycklar och
  visar tillägg, borttagna och (via `replaces`) ersatta noder. `templateIgnoredKeys` minns det
  användaren valt bort. `templateVersion` visar om templaten ändrats.

### Delning
`ShareCodec`: `GG1:` + base64(gzip(JSON i template-formatet)). Används för en template, ett mål med
delgraf och backup av alla mål. Endast urklipp eller fil. Import är opålitlig: storlek begränsas
före och efter uppackning, `ImportValidator` kontrollerar fält, typer, längder, djup och antal.
Import slår ihop (dubblettkoppling som ovan) och ersätter aldrig befintliga mål. Export tar bara med
målen, aldrig klar-status, datum eller räknarvärden.

## 6. Recept

### Ny kravtyp
1. Klass i `model` som implementerar `Requirement` (progress från `GameData`/räknare).
2. Ny konstant i `RequirementType` (namnet blir permanent).
3. Läsning i rätt tracker och fält i `GameSnapshot`/`GameData` om ny data behövs; bevaka bara de mål som finns.
4. Nyckel i `TemplateKeys`, nodformat i `JsonTemplate` (läsa) och `TemplateExport` (skriva), `ImportValidator`.
5. UI: `GoalEditDialog`, ikon/text i `GoalRow`/`UiText`.
6. Ny schemaversion (se §4) och tester (modell, serializer, migrering, template-format).

### Ny handplockad template
1. JSON-fil i `template/handpicked/`, lägg till i `index.json`, välj `category`.
2. Hämta siffror från OSRS Wiki; lägg en sektion i `docs/template-verification.md` med länkar och
   **(uncertain)** där något inte kunde bekräftas. Lämna `verifiedBy`/`verifiedAt` tomma.
3. Bara grenarna "Lås upp" och "Skaffa", inga wield-krav. Återanvänd andra templates med `{"template": …}`.
4. Test (t.ex. i `HandpickedTemplatesTest` eller ett tematest). Höj `version` vid ändring av befintlig template.

### Ny config-post
1. `@ConfigItem` i `GielinorGoalsConfig` (grupp `gielinorgoals`), i rätt `section`, med `position`.
2. Nyckeln är permanent – byt aldrig namn utan migrering.
3. Tredjepartsserver: av som standard och med RuneLites `warning`-text (se AGENTS.md).
4. Behöver UI:t byggas om: lägg nyckeln i `onConfigChanged` i pluginet.
