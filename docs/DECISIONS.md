# Beslut

Korta beslutsposter. Nya beslut läggs **sist** med nästa nummer. Ett ändrat beslut får en ny post
som hänvisar till den gamla; gamla poster skrivs inte om. Datum = när beslutet togs eller
infördes (från git-historiken där inget annat är känt).

Format: **Beslut** · **Datum** · **Varför** · **Konsekvens**

---

### D1. Popup: eget overlay TOP_CENTER
- **Beslut:** Klarade mål visas i ett eget overlay (`GoalCompletedOverlay`, `OverlayPosition.TOP_CENTER`), inte i spelets popup-interface. Ljudet är spelets egna ljudeffekter (`CompletionSound`: Trophy ding, Fanfare, Relic unlock, Twinkle, Crystal chime), separat för delmål och huvudmål.
- **Datum:** 2026-11-20
- **Varför:** Spelets popup kan inte styras utan att röra interface-widgets, och vi behöver kö, hover-paus och egen text. Spelets ljud följer spelarens volyminställning.
- **Konsekvens:** Config `popupLevel` (All goals / Only main goals / Off), `popupDuration`, `soundEnabled`, `goalSound`, `rootGoalSound`. Popupen stannar kvar medan musen är över den.
- Utseende och ljud för huvudmål är ändrade i D51.

### D2. Popup bara för nya, automatiska avbockningar
- **Beslut:** Ett delmål som klaras i samma batch som en förfader ger ingen egen popup. Ingen popup under första synken (`InitialSync`), vid profilbyte eller vid manuell avbockning.
- **Datum:** 2026-11-20
- **Varför:** Undvika popup-storm vid inloggning och dubbla notiser för samma framsteg.
- **Konsekvens:** Mål som klaras under första synken får ≈-datum (`completedAtApprox`).
- Hur huvudmålets popup ser ut och när ett räknarmål är tyst: se D51.

### D3. Completed är en logg, inte en flytt
- **Beslut:** Klara mål ligger kvar nedtonade i trädet. Fliken Completed är en logg över avbockningar. Mål som upptäcks redan klara får ≈-datum. `createdAt` och "tog X dagar" visas och kan stängas av (`showTimeToComplete`).
- **Datum:** 2026-11-21
- **Varför:** Strukturen ska vara stabil; att flytta mål skulle bryta föräldrar och delade mål.
- **Konsekvens:** `hideCompleted` döljer klara mål i panelen. Inga datum hittas på för gamla mål (null).

### D4. Målen är en DAG
- **Beslut:** Delmål kan ha flera föräldrar. Lagras platt med `childIds` och `rootIds` (schema 7).
- **Datum:** 2026-11-21
- **Varför:** Samma quest eller nivå krävs av många mål och ska bara göras/klaras en gång.
- **Konsekvens:** Flytt gäller en koppling under en förälder. Templates kopplar in befintliga mål med samma krav i stället för dubbletter.

### D5. Aggregerade mål
- **Beslut:** Aggregat räknar **direkta** delmål ("X av Y") och är ihopfällda som standard (panel och karta).
- **Datum:** 2026-11-21
- **Varför:** Stora listor (t.ex. alla CA:s) skulle annars dränka panelen.
- **Konsekvens:** Ett aggregat utan krav klaras när alla direkta delmål är klara.

### D6. Källor för kill count
- **Beslut:** Chattmeddelanden vinner alltid. `NpcLootReceived` räknar vanliga NPC:er. Hiscores används som startvärde (på som standard; Jagex förstapartstjänst via RuneLites `HiscoreClient`) och bara om de är högre. Manuella räknare för resten.
- **Datum:** 2026-11-21
- **Varför:** Chatten är exakt; hiscores släpar och kräver rank; loot är det enda för NPC:er utan KC-meddelande.
- **Konsekvens:** NPC-loot räknas bara från att ett mål följer NPC:n. Hiscores hämtas med cooldown (10 min efter login, 30 s efter nytt mål). Ingen tredjepartsvarning behövs eftersom tjänsten är Jagex egen.

### D7. Genererade templates före handplockade
- **Beslut:** Templates som kan genereras ur speldata (quests, diaries, skills, CA:s) byggs i kod; handplockade JSON-filer bara där det behövs. Katalogen listar genererade först.
- **Datum:** 2026-11-21
- **Varför:** Genererade är alltid kompletta och kräver ingen manuell verifiering.
- **Konsekvens:** Quest-kedjor kommer från `quest-requirements.json`.

### D8. Handplockad data verifieras av produktägaren
- **Beslut:** Data från OSRS Wiki skrivs in av utvecklaren, men verifieras av produktägaren (`verifiedBy`/`verifiedAt` i filen, checklista i `template-verification.md`). Osäkra uppgifter märks **(uncertain)**.
- **Datum:** 2026-11-23
- **Varför:** En agent kan läsa fel på wikin; spelaren ska kunna lita på siffrorna.
- **Konsekvens:** Ny handplockad data är inte "klar" förrän den har en sektion i verifieringslistan.

### D9. Templates: bara "Lås upp" och "Skaffa"
- **Beslut:** Handplockade templates har bara grenarna för att låsa upp och skaffa, inga krav för att bära/använda (wield). Quest cape räknar inte miniquests. Paket består bara av `template`-referenser.
- **Datum:** 2026-11-23
- **Varför:** Wield-krav dubblerar skill-mål och gör träden stora. Paket ska uppdateras automatiskt när deras delar ändras.
- **Konsekvens:** `QuestCapeExclusions` listar miniquests. Referenser löses i katalogen med cykelkontroll.

### D10. Egna templates och delning
- **Beslut:** Egna templates lagras globalt (alla konton). Delning bara via urklipp eller fil (`GG1:`-strängar), aldrig via en server. Import slår ihop och ersätter aldrig.
- **Datum:** 2026-11-23
- **Varför:** Inga tredjepartsservrar, ingen moderering, inget IP-läckage. Import får aldrig förstöra befintliga mål.
- **Konsekvens:** Import valideras strikt (`ImportValidator`, storleksgränser mot gzip-bomber). Export innehåller aldrig status, datum eller räknarvärden.

### D11. Kartan
- **Beslut:** Kartan är ett eget fönster med egen lagerlayout (förenklad Sugiyama, inga nya beroenden). Rötter överst, en rot åt gången som standard, egen utfällning skild från panelens.
- **Datum:** 2026-11-23
- **Varför:** Plugin Hub tillåter inte godtyckliga beroenden; sidopanelen är för smal för en graf.
- **Konsekvens:** Layouten är deterministisk och cachas (`MapLayoutCache`). Fönstrets position sparas i den dolda config-posten `mapWindowBounds`.

### D12. Dra och släpp bara bland syskon
- **Beslut:** En rad dras i sitt grepp och kan bara flyttas bland syskonen under samma förälderrad. Ordningen är prioritet i "Nästa mål". Esc eller släpp utanför avbryter.
- **Datum:** 2026-11-24
- **Varför:** Att byta förälder genom att dra är lätt att göra av misstag i en DAG; indrag/utdrag finns redan.
- **Konsekvens:** Egna muslyssnare, inte Swings DnD. Esc via key binding, inte `KeyboardFocusManager`.

### D13. Varje formatändring får en schemaversion
- **Beslut:** Varje ändring av sparformatet, även ett nytt valfritt fält eller en ny kravtyp, höjer `schemaVersion` och får ett migreringssteg med test.
- **Datum:** 2026-11-20
- **Varför:** En äldre pluginversion laddar då en nyare fil skrivskyddat i stället för att tyst kasta bort okända fält när den sparar.
- **Konsekvens:** Rådata sparas som `goalsBackupBeforeV<N>` före migrering och som `goalsCorruptBackup` om den inte går att läsa.

---

## Beslut hittade i koden och historiken

### D14. Automatisk avbockning är spärrad
- **Beslut:** Ett klart mål avmarkeras aldrig automatiskt.
- **Datum:** 2026-11-20
- **Varför:** Föremål förbrukas och XP-mål ska inte "ångras" (t.ex. barrows gloves som används).
- **Konsekvens:** Bara användaren kan avbocka. `countsAlso` och `doneWhen` finns för förbrukade resurser.
- Undantag (D3, 2026-12-16): ett aggregerat mål utan eget krav öppnas igen när ett av dess delmål avmarkeras manuellt och alla delmål inte längre är klara. Det gäller inte om det avmarkerade delmålets krav redan är uppfyllt i spelet.

### D15. Profilbyten skyddas
- **Beslut:** All speldata bär sin RS-profil och ignoreras om en annan profil är laddad. Dialoger fångar profilen (`ProfileGuard`).
- **Datum:** 2026-11-23
- **Varför:** Modala dialoger låter EDT köra vidare; mål kunde annars hamna på fel konto.
- **Konsekvens:** Dialogresultat kastas tyst efter ett kontobyte.

### D16. Panelen byggs inte om vid varje spellägesändring
- **Beslut:** Bara de rader vars progress ändrats uppdateras; full ombyggnad bara när grafen ändras.
- **Datum:** 2026-11-23
- **Varför:** Prestanda; GameTick ger uppdateringar ofta.
- **Konsekvens:** `GoalManager` har en `revision` som UI:t jämför med.

### D17. Bank och seed vault cachas per profil
- **Beslut:** Bank och seed vault räknas från senast de var öppna och cachas i config per RS-profil. Runor i rune pouchen räknas via varbits.
- **Datum:** 2026-11-20 / 2026-11-21
- **Varför:** Containrarna går bara att läsa när de är öppna.
- **Konsekvens:** Item-mål kan visa gammal bankdata tills banken öppnas.

### D18. Ungefärliga drop rates
- **Beslut:** Drop-källor kan märkas `approximate` med en förklarande text (t.ex. raids där chansen beror på poäng).
- **Datum:** 2026-11-24
- **Varför:** Torrhetsmätaren ska inte ge falsk precision.
- **Konsekvens:** Schema 16.

### D19. Templates har innehållsversioner
- **Beslut:** Varje handplockad template har `version` som höjs vid ändring, och `replaces` för att visa bytta noder som ändringar.
- **Datum:** 2026-11-23
- **Varför:** "Update from template" ska kunna säga att något har ändrats och vad.
- **Konsekvens:** `templateVersion` sparas på template-roten (schema 13).

### D20. Fästa mål på skärmen (mini-tracker, issue #5)
- **Beslut:**
  1. **Visningsform** väljs i config. Standard är en **overlay-panel** (en rad per fäst mål med ikon, titel, "1 240 / 5 000" och progressbar, flyttbar som XP-trackerns canvas). Alternativet är **InfoBox** (ikon + kort text, detaljer i tooltipen) via `InfoBoxManager`.
  2. **Högst 5 fästa mål** samtidigt. Ett försök att fästa ett sjätte ger ett tydligt meddelande.
  3. Fästningen **sparas per RS-profil** och finns kvar efter omstart. Ett borttaget mål lossas automatiskt.
  4. **Typspecifik extrainfo:** drop-mål visar torrhetsmätarens kortform och KC-mål sitt KC. ETA kommer med #7; raden byggs så att en extra rad är lätt att lägga till.
  5. **När ett fäst mål klaras** visar raden ✓ och pulsar kort. Config `unpinCompleted` (standard på) lossar det sedan automatiskt; är den av ligger det kvar nedtonat.
- **Datum:** 2026-12-16
- **Varför:** Användningsfallet är att se t.ex. blood runes "1 240 / 5 000" medan man spelar utan att öppna panelen, som när man fäster XP i XP-trackern. InfoBox passar den som redan har många infoboxar; overlay-panelen ger plats för progressbar och extrainfo.
- **Konsekvens:** Ordnad lista `pinnedIds` i profilens målfil (schema 17), så att fästningen följer målen, sparas i samma skrivning och blir skrivskyddad med resten av en nyare fil. Klara mål går inte att fästa. Lossningen av borttagna och klara mål sker när målen sparas. Overlayens värden räknas om när progressen ändras, aldrig per frame.

### D21. Deposit box och lastrum räknas (issue #20)
- **Beslut:**
  1. **Deposit box:** det som försvinner ur inventory och utrustning medan interfacet `BankDepositbox` är öppet läggs till i bankcachen (D17).
  2. Finns ingen bankcache skapas en med bara det inlämnade och `savedAt` = 0 ("aldrig sedd"). Panelen ber då fortfarande om att banken öppnas. En inlämning ändrar aldrig "Bank last seen".
  3. **Lastrum:** innehållet räknas bara medan spelaren är ombord på sin egen båt och cachas inte.
  4. När lastrummet börjar räknas startar ett tyst synkfönster (`InitialSync`): mål som klaras då får ≈-datum och ingen popup.
- **Datum:** 2026-12-16 (4: 2026-12-19)
- **Varför:** Framsteg ska inte sjunka efter en inlämning. Lasten kan gå förlorad när båten sjunker och är inte åtkomlig på land.
- **Konsekvens:** Framsteg hoppar vid på- och avstigning, men klara mål förblir klara (D14). Kända begränsningar:
  - Under fönstrets 10 s är alla avbockningar tysta, även t.ex. en ny level.
  - Enligt andra plugins uppdateras lastrummets container bara medan det är öppet. Före första öppningen efter inloggning räknas det i så fall inte, och sådant besättningen lägger in syns först när det öppnas igen.
  - Kapsejsning känns igen på att båtens hamn-varbit är 254 och sparad hp 0 (enligt pluginet Dude, Where's My Stuff, inte bekräftat i spelet).
  - Dör eller förlorar man föremål medan deposit box är öppen räknas de som inlämnade tills banken öppnas.
  - Andra vägar till banken använder andra interface och räknas först när banken öppnas: imp-in-a-box (`BankDepositImp`), Grand Exchange "Collect to bank" och looting bagens innehåll (knappen finns i deposit box-interfacet, men bagen räknas inte och dess innehåll är inte säkert känt). Känt innehåll i förvaringar i inventory räknas direkt efter **Empty containers**, med undantagen i D55.

### D22. Förvaringar utan container räknas efter Check (issue #20)
- **Beslut:**
  1. Fish barrel, log basket, coal bag, gem bag och herb sack (med varianter) räknas från spelets svar på **Check**. Ingen löpande räkning via fångstmeddelanden, utom det en öppen förvaring samlar medan innehållet är känt (D44).
  2. Är innehållet osäkert räknas det inte. Det glöms vid menyval på förvaringen som kan ta ut något, bankens och deposit boxens knappar för att tömma behållare, död, utloggning, tappad anslutning, när förvaringen inte längre bärs, när Check inte ger ett svar som går att tolka, och när RuneScape-profilen byts.
  3. XP som kan betyda att innehåll förbrukats direkt ur förvaringen glömmer det också: Smithing för coal bag, och Firemaking, Hunter och Construction för log basket.
  4. Skyddsnät: ökar ett föremål i inventory, utrustning, bank, seed vault eller lastrum dras lika mycket av från förvaringen. Ersatt av en smalare regel i D44 (2026-12-21).
  5. Deposit box (D21): klick som fyller en förvaring gör att minskningar i inventory inte räknas som inlämnade de närmaste tre ticken. Det som hamnar i rune pouch eller plank sack dras av från det inlämnade.
  6. **Fill och Use** (2026-12-19, efter test i spelet): det spelaren själv flyttar från inventory till en förvaring förs över till dess innehåll, så att totalen är oförändrad. Var innehållet okänt räknas bara det flyttade. Nästa Check ersätter värdet. En minskning räknas som flytt bara om allt detta stämmer:
     - Det är den första minskningen av föremål som förvaringen kan innehålla, inom tre tick efter klicket, och förvaringen bärs.
     - Föremålen har inte hamnat i bank, seed vault eller lastrum, och inget annat har dykt upp i inventory i samma tick.
     - Inget annat klick som kan ta föremål ur inventory gjordes strax före eller efter, och ingen XP kom i en skill som kan förbruka föremål.
     - Det flyttade får plats. Får det inte plats ihop med det gamla innehållet räknas bara det flyttade.
  7. Inget sparas mellan inloggningar. Vid världsbyte behålls innehållet, eftersom det inte kan ändras under bytet.
- **Datum:** 2026-12-19
- **Varför:** Innehållet finns varken i containrar eller kända varbits. Klara mål öppnas aldrig igen (D14), så ett för högt antal ger en permanent felaktig avbockning; ett för lågt rättas av nästa Check.
- **Konsekvens:** Antalet kan vara för lågt tills nästa Check:
  - Det som tillkommer i en öppen förvaring räknas först vid nästa Check (ändrat i D44 för allt utom herb sack). Är det oklart om föremål flyttats med **Fill** eller **Use** sjunker antalet tills Check.
  - Lämnar man in något i en deposit box precis efter att ha fyllt en förvaring räknas det först när banken öppnas.
  - Töms en enskild förvaring med **Empty** i en deposit box sjunker antalet tills banken öppnas. **Empty containers** räknas direkt, med undantagen i D55 (2026-12-27).
  - Andra gem-behållare (pouch, satchel, tote, sack) räknas inte (ändrat i D50).
  - Meddelandetexterna kommer från andra plugins källkod och OSRS Wiki och ska bekräftas i spelet (TESTGUIDE §15).

### D23. Plank sack räknas via varbits (issue #20)
- **Beslut:** Plankorna läses ur `PLANK_SACK_PLAIN` … `PLANK_SACK_ROSEWOOD` och räknas oavsett var säcken finns, precis som rune pouchen (D17).
- **Datum:** 2026-12-19
- **Varför:** Varbitarna hör till spelaren, inte till föremålet, och uppdateras av servern. Andra plugins räknar på samma sätt.
- **Konsekvens:** Att värdena gäller när säcken ligger i banken, och vad som händer om den förstörs, är inte bekräftat i spelet (TESTGUIDE §15).

### D24. Collection log är egna måltyper (issue #6)
- **Beslut:**
  1. "Föremålet finns i collection loggen" är en egen måltyp (`COLLECTION_LOG_ITEM`), skild från item-mål som räknar det man äger nu. Ett loggat föremål som man inte längre äger är klart, utan särskild märkning.
  2. Totalt antal loggade föremål är en egen måltyp (`COLLECTION_LOG_COUNT`) som följer spelets egen räknare.
  3. En sida som inte är läst ger **okänt**, inte "saknas". Målet visar då ett tips i hover-texten om hur loggen läses.
- **Datum:** 2026-12-19
- **Varför:** Att äga och att ha loggat är olika saker: ett föremål kan vara sålt eller förbrukat men loggat, eller köpt men inte loggat.
- **Konsekvens:** Schema 18. Samma föremål kan vara både ett item-mål och ett loggmål.

### D25. Collection loggen läses passivt, och bara den egna
- **Beslut:**
  1. Pluginet läser bara det spelet ändå skickar: sidans container när spelaren öppnar den, scriptet per föremål när spelaren klickar på **Search** i loggen, spelets räknare, listan med senaste föremål, och chattraden/popupen om nya föremål. Det skickar aldrig klick eller menyval. (Andra pluginer startar sökningen åt spelaren; det gör vi inte.)
  2. Någon annans logg (adventure log i deras hus) visas i samma gränssnitt. Det som läses väntar två tick och kastas om spelets flagga för en annans logg är satt under tiden.
  3. Föremål som en gång lästs tas aldrig bort. Cachen sparas per RS-profil (`collectionLogCache`), som D17.
  4. Delar flera loggföremål namnet i chattraden gissas inget; målet väntar på en källa med item-id.
- **Datum:** 2026-12-19
- **Varför:** Fel avbockning är värst, eftersom klara mål inte öppnas igen (D14). Att köra menyval åt spelaren skickar handlingar till servern.
- **Konsekvens:** Spelaren måste själv öppna sidan eller klicka på Search en gång. Därefter följer pluginet med medan man spelar, även om chattens och popupens besked är avstängda (via senaste föremål och räknaren).

### D26. Loggade föremål annonseras bara när de kom medan man spelade
- **Beslut:** Föremål som lästs ur loggen bockas av tyst med ≈-datum, även om sidan tidigare var läst som "saknas". Föremål som spelet meddelar, eller som dyker upp i senaste föremål under sessionen, ger popup direkt, även om sidan aldrig är läst.
- **Datum:** 2026-12-19
- **Varför:** Regeln "tyst första gången datan blir känd" räcker inte här: en ny drop på en oläst sida är en riktig händelse, och en omläsning efter spel på mobilen är det inte.
- **Konsekvens:** `Requirement.isLive` låter en kravtyp själv avgöra vilket det är. Övriga kravtyper följer den gamla regeln.

### D27. Kill count läses inte ur collection loggen
- **Beslut:** Sidornas kill count i loggen används inte som källa.
- **Datum:** 2026-12-19
- **Varför:** Talen ligger i några delade varps som byter betydelse med sidan. Läses de mitt i ett sidbyte hamnar ett tal på fel boss, och ett fel värde kan bocka av ett mål för gott. Chatt, hiscores och loot täcker redan behovet.
- **Konsekvens:** KC-mål fungerar som förut (se ARCHITECTURE.md §2, Räknare).

### D28. Collection log-templates byggs ur spelets cache (issue #17)
- **Beslut:**
  1. En template per sida i loggen med sidan som val, och en för totalt antal. Ingen per flik.
  2. Templaten känner bara till loggens uppbyggnad (`CollectionLogSource`), inte hur loggen läses. Vad som är loggat avgör loggmålen själva.
  3. KC-mål är valfritt, med 0 (inget mål) som förval: en green log är klar när alla föremål finns, även på få kills. Det går bara att få på sidor som hör till precis en hiscore-aktivitet (`CollectionLogActivities`), inte på sidor med flera bossar eller svårighetsgrader.
  4. Sidans struct-id sparas på målet. Finns sidan inte längre säger "Update from template" det, i stället för att falla tillbaka på en annan sida.
- **Datum:** 2026-12-19
- **Varför:** Nya sidor och föremål i spelet följer med utan ny version av pluginet. Ändras läsningen efter test i spelet behöver templates inte röras.
- **Konsekvens:** Templaten kräver att man har varit inloggad. Uppdateringsmärket på raden visas inte för den (som för combat achievements); spelaren väljer själv "Update from template...".

### D29. Torrhetsmätare även på loggmål
- **Beslut:**
  1. Loggmål kan ha en `DropSource`. Templaten tar rates från de övriga templates, och en boss-rate bara på bossens egen sida. Inga nya rates har lagts till.
  2. Mätaren visas först när sidan är läst, eftersom föremålet annars redan kan finnas i loggen.
  3. "Got it at X kc" sparas bara när föremålet kom medan man spelade (D26).
- **Datum:** 2026-12-19
- **Varför:** Samma rate på två ställen skulle kunna glida isär, och en mätare på ett redan loggat föremål är missvisande.
- **Konsekvens:** Item-mål fungerar som förut. Källan på ett loggmål kan inte ändras i redigeringsdialogen, men finns kvar när målet redigeras.

### D30. Fliken Ready: en regel för "vad kan jag göra nu?" (issue #8)
- **Beslut:** En egen flik **Ready** mellan Active och Completed visar en platt lista över mål som går att göra nu. Ett mål är möjligt när det inte är klart, inte är ett rent räknarmål (aggregat utan eget krav) och alla dess delmål är klara. Fliken, Next goals-overlayn och kartans markering läser samma urval (`ReadyGoals`).
- **Datum:** 2026-12-19
- **Varför:** Trädet visar struktur, inte vad som är nästa steg. Med olika regler skulle overlayn kunna föreslå det fliken säger är omöjligt.
- **Konsekvens:** Under ett klart mål letas inget. Ett aggregat med eget krav (t.ex. en diary med alla uppgifter klara) föreslås nu också i overlayn och på kartan. Blockerade quests föreslås inte längre där.

### D31. Questkrav kontrolleras mot questdatabasen
- **Beslut:** Quest-mål kontrolleras mot `QuestRequirementsDb`: skills, quest points, direkta förkrav-quests och delkrav ("Started X"). Skills jämförs med den riktiga nivån. Ett **boostbart** krav som inte nås räknas som saknat men märks "(boostable)", om inte användaren själv har bockat av ett nivåmål som täcker det. Det som inte går att läsa (före inloggning, quest som saknas i databasen, "started up until …") är okänt: questet räknas som möjligt, men raden säger att kraven inte är kontrollerade. Ett säkert saknat krav vinner över okända. Ett **påbörjat** quest räknas som möjligt även om krav saknas; det som saknas syns på raden. Gäller även overlayn och kartan.
- **Datum:** 2026-12-19
- **Varför:** Databasen säger inte hur mycket en skill går att boosta, och en påhittad gräns vore handplockad data. Spelaren ser märkningen och avgör själv. Ett påbörjat quest går bevisligen att starta, t.ex. med en boost.
- **Konsekvens:** Föremål, strid, kudos m.m. (databasens `note`) kontrolleras inte, och hover-texten säger därför bara vad som är kontrollerat. Databasens krav gäller hela questet, så ett quest som går att påbörja men inte slutföra räknas som blockerat tills det är påbörjat.

### D32. Direkta förkrav läses från spelet
- **Beslut:** För ej klara quest-mål bevakar `WatchedAchievements` även questets direkta förkrav, så att ett quest utan utfälld kedja kan kontrolleras. Ingen ny tracker, inget nytt event och inget sparas.
- **Datum:** 2026-12-19
- **Varför:** Annars vore "tidigare quests" okänt för alla quests utan kedja.
- **Konsekvens:** Några fler quest-script högst var femte tick, som för `doneWhen`.

### D33. Gruppering och blockerade quests
- **Beslut:** Grupper i ordningen Quests, Skills, Items, Collection log, Kills, Diaries, Combat achievements, Other, med målens egen ordning inom gruppen. Quests som saknar krav ligger sist i **Blocked quests**, ihopfälld från början, med "Needs 70 Agility, …". Ett delat mål visas en gång under den förälder där det nås först; "(+N more)" och hover-texten visar resten.
- **Datum:** 2026-12-19
- **Varför:** Listan ska gå att skumma, och ett blockerat quest ska inte försvinna utan förklaring.
- **Konsekvens:** Vilka grupper som är ihopfällda sparas inte (ingen schemaversion, ingen config) utan gäller tills klienten eller pluginet startas om.

### D34. Overlayn när allt är blockerat
- **Beslut:** Finns det mål kvar men alla är quests som saknar krav visar overlayn "No goals ready", det första blockerade questet och vad det behöver, samt hur många fler som är blockerade. Kartan markerar då inget.
- **Datum:** 2026-12-19
- **Varför:** Om overlayn bara försvann skulle det se ut som ett fel eller som att allt är klart.
- **Konsekvens:** `NextGoals.View` bär både rubrik och rader.

### D35. Ready-fliken byter bara ut det som ändrats
- **Beslut:** Varje rad har en jämförbar modell. Är alla lika uppdateras bara progressen; annars byts bara de rader ut som skiljer. Listan uppdateras bara när fliken visas, antalet i flikens namn alltid.
- **Datum:** 2026-12-19
- **Varför:** D16, och Quest cape ger runt 200 rader. Att ta bort och lägga tillbaka alla rader tog cirka 150 ms, att byta en rad några få ms.
- **Konsekvens:** Nya uppgifter på en rad måste in i `ReadyRow.Model` (eller `update()`), annars visas de inte.

### D36. Äventyrsdagboken: mål och milstolpar (issue #13)
- **Ersatt av D52:** dagboken är borttagen.
- **Beslut:**
  1. Dagboken heter **Adventure journal** och öppnas med knappen **Journal** i Completed-fliken, i ett eget fönster. Texten är berättande i jagform på engelska, ur färdiga mallar.
  2. Den tar med klara mål och kontots milstolpar även utan mål: quests och miniquests, diaries, combat achievement-nivåer, skillnivåerna 50, 60, 70, 80, 90 och 99 samt nya loggföremål. Recipe for Disasters delar räknas inte.
  3. Ett borttaget eller avbockat mål försvinner ur dagboken. Milstolpen finns kvar.
  4. Mål med ≈-datum berättas i en egen mening om att de upptäcktes den dagen. Dagens alla händelser finns i en ihopfälld lista.
- **Datum:** 2026-12-20
- **Varför:** "Diary" förväxlas med Achievement Diaries. Lägre nivåer kommer flera om dagen på ett nytt konto.
- **Konsekvens:** Milstolpar sparas för sig och målen läses ur trädet, så de paras ihop när texten byggs. Bara det egna kontot, och inget skickas ut.

### D37. Milstolpar som pluginet missat berättas utan dag
- **Ersatt av D52:** dagboken är borttagen.
- **Beslut:** Senast kända läge sparas per profil. Det som skiljer vid inloggningen (mobilen, pluginet avstängt, synkfönstret) blir en milstolpe märkt som upptäckt. Första läsningen av en profil, eller av något utan känt läge, berättar inget. Ett loggföremål upptäcks bara om det var känt som saknat.
- **Datum:** 2026-12-20
- **Varför:** Spel på mobilen ska synas, men ett datum får aldrig hittas på (D3), och okänt är inte samma sak som ej klart (D24).
- **Konsekvens:** Det som nås under de första 10 sekunderna efter inloggning eller världsbyte blir också upptäckt. Har flera skillnivåer passerats berättas bara den högsta. Ett nytt quest som RuneLite inte kände till förrän efter att det klarats berättas inte.

### D38. Riktning, inte antal, skiljer en lång frånvaro från en felaktig läsning
- **Ersatt av D52:** dagboken är borttagen.
- **Beslut:**
  1. Vid inloggningen finns ingen gräns för antalet. Data som inte har kommit läses som "ej klart", och ett känt klart läge går aldrig tillbaka. Därför kan en för tidig läsning inte ge påhittade milstolpar på ett känt konto.
  2. Inget läses förrän profilen varit densamma i 17 tick och Hitpoints-XP har kommit.
  3. Blir fler än tre av samma sort klara i en läsning mitt under spel sparas de som upptäckta i stället för att kastas. Hände det direkt efter profilens allra första läsning var den för tidig, och bara läget rättas.
- **Datum:** 2026-12-20
- **Varför:** En antalsgräns skulle kasta en äkta lång mobilperiod.
- **Konsekvens:** Många händelser på en gång sammanfattas i texten med antal.

### D39. Tillfälliga stats skriver aldrig över läget
- **Ersatt av D52:** dagboken är borttagen.
- **Beslut:** Stats läses inte i Last Man Standing (`BR_INGAME`). Dessutom förkastas en läsning där någon skill ligger under den kända nivån, sjunker, eller ökar mer än 250 000 XP på en gång. Då gäller det alla skills tills värdena är rimliga igen.
  Ligger någon skill under den kända nivån vid **tre inloggningar i rad**, med minst en timme mellan dem, är det den kända nivån som är fel. Då rättas alla nivåer tyst, och skillmilstolpar som kontot bevisligen inte nått tas bort.
- **Datum:** 2026-12-20
- **Varför:** Ingen säker varbit hittades för Emir's Arena. XP sjunker aldrig på riktigt, så en enda sänkt skill avslöjar att statsen är tillfälliga.
- **Konsekvens:** Får man mer än 250 000 XP på en gång på riktigt kommer nivån med som upptäckt vid nästa inloggning. Kvarvarande lucka: loggar man in mitt i en match utan varbit, där ingen skill är lägre än den kända, godtas de tillfälliga nivåerna. Skillnivåer slutar då samlas tills läget läkt efter tre inloggningar.
  - En inloggning mitt i en match är ovanlig, tre i rad mycket ovanligt, och fler än tre skulle låta felet ligga kvar länge. Timmen gör att en och samma match inte räcker även om man loggar in flera gånger under den. Världsbyte, återanslutning och att slå på pluginet räknas inte, och en rimlig läsning nollställer räkningen.
  - Att klientens XP ändras i dessa lägen är inte bekräftat (TESTGUIDE §18).

### D40. Dagboken har en egen fil och version
- **Ersatt av D52:** dagboken är borttagen.
- **Beslut:** Nyckeln `adventureJournal` per RS-profil med egen `version` (1). Milstolpar och känt läge sparas tillsammans. Varje milstolpe sparas en gång, högst 3 000. En trasig fil säkerhetskopieras och läsbara milstolpar behålls, men läget börjar om. En nyare fil skrivs aldrig över.
- **Datum:** 2026-12-20
- **Varför:** Målfilens schemaversion behöver inte höjas, och en äldre pluginversion rör inte nyckeln.
- **Konsekvens:** D13 gäller även här: varje ändring av formatet höjer dagbokens version. Läget är cirka 12 kB och en helt full dagbok cirka 150 kB (mätt i test).

### D41. Hiscore-värden ger ungefärligt datum
- **Beslut:** Mål som klaras av ett värde från hiscores får alltid ≈-datum. Chatt och loot ger fortfarande exakt datum.
- **Datum:** 2026-12-20
- **Varför:** Hiscores säger inte när antalet nåddes, och dagboken skulle annars berätta det som dagens händelse.
- **Konsekvens:** Popupen kommer som förut. Mål som redan klarats så behåller sitt gamla datum.

### D42. Dagbokens text väljs ur datum och händelse
- **Ersatt av D52:** dagboken är borttagen.
- **Beslut:**
  1. Varje mening väljer mall ur datumet, meningstypen och sin första händelse. Ingen slump, och valet sparas inte.
  2. Högst tre namn per sort, sedan "and 4 more". Upptäckta milstolpar har en egen mening, "While I was away from these pages, I …", och skrivs med antal när de är fler än sex.
  3. Mål med ≈-datum står sist: "… already behind me, though I can't say since when". Mål utan datum ligger på en egen sida, "Before this journal".
  4. Samma sak berättas en gång. Säkrast tid vinner: milstolpe med tid, mål med exakt datum, upptäckt milstolpe, mål med ≈-datum, mål utan datum. Ett föremålsmål räknas som samma sak som loggföremålet bara samma dag.
- **Datum:** 2026-12-20
- **Varför:** En gammal dag ska läsas likadant varje gång, och en ny händelse ska inte ändra ordvalet i dagens andra meningar.
- **Konsekvens:** Ändras antalet mallar eller deras ordning får gamla dagar ny text; ett test låser en av dem. Byter man tidszon kan händelser nära midnatt byta dag, precis som i Completed.

### D43. Dagboksfönstret visar en månad i taget
- **Ersatt av D52:** dagboken är borttagen.
- **Beslut:** Nyaste dagen först, med en månad i taget. Vald månad, läsposition och utfällda listor behålls när något nytt händer, men nollställs vid profilbyte. Står man högst upp i den nyaste månaden följer fönstret med till en ny månad, och när det öppnas visas alltid det nyaste. All text från mål och milstolpar visas i textfält som inte kan tolka HTML.
- **Datum:** 2026-12-20
- **Varför:** Ett fullt konto har flera års dagar. Måltitlar kan komma från importerade templates.
- **Konsekvens:** Utfällda listor och vald månad sparas inte. Dagboken går att läsa först när man varit inloggad, eftersom klienttråden laddar den då.

### D44. Förvaringar behåller sitt innehåll vid insamling (issue #22)
- **Beslut:**
  1. **Skyddsnätet i D22.4 blir smalare.** En nettoökning dras av från förvaringens kända innehåll bara om
     - den hamnat i bank, seed vault eller lastrum (t.ex. när banken öppnas efter att Woodcutting Leprechaun lämnat korgens stockar där), eller
     - den kommer i inventory eller utrustning inom tre tick efter ett klick som kan flytta föremål. Det gäller alla klick utom de ofarliga i `StorageFills` (gå, hugga, fiska, bryta, plocka upp, anfalla, öppna banken …) och uttag ur banken. **Continue** räknas inte som ofarligt, eftersom en dialog efter Check kan tömma korgen i inventory.
     Insättning och uttag ändrar inte summan och påverkar inte förvaringen. Vanlig insamling till inventory räknas direkt, och förvaringens innehåll ligger kvar.
  2. **Öppen förvaring som samlar räknas** när innehållet är känt. Ett föremål läggs till för varje fångstmeddelande som nämner det, om allt detta stämmer:
     - XP i insamlingsskillen samma tick: Woodcutting för log och forestry basket, Fishing för fish barrel, Mining för coal bag och gem bag.
     - Förvaringens öppna variant bärs, och innehållet är känt (även som tomt).
     - Föremålet har inte ökat någon annanstans, varken samma tick eller nästa. Det räknas därför ett tick senare.
     - Det får plats, och förvaringen har inte lästs med Check samma tick.
     Mönstren är konstanter i `CheckedStorages` (`LOGS_GATHERED`, `FISH_GATHERED`, `COAL_GATHERED`, `GEM_GATHERED`). Ett okänt föremål i ett känt mönster ger ingen ökning, bara `log.debug` med texten. Det gör också XP i insamlingsskillen med en öppen, känd förvaring utan känt meddelande, med ticketets meddelanden.
  3. **Herb sack ingår inte i punkt 2.** Upplockade örter i en öppen säck ger varken XP eller något känt meddelande.
  4. **"The … is empty"** gör innehållet känt som tomt i stället för okänt.
  5. **Tipset** *"Use Check on your … to count what is in it."* visas bara när förvaringens innehåll är okänt (`GameData.getKnownStorages`).
- **Datum:** 2026-12-21
- **Varför:** Skyddsnätet i D22 drog av varje ny stock, fisk, kolbit, gem och ört i inventory från förvaringen, så summan stod still och Check behövdes hela tiden. Det som tar ut föremål utan klick på förvaringen täcks redan av XP-regeln (eldar, fällor, smältning), död och bankvägen.
- **Konsekvens:** Antalet kan fortfarande vara för lågt, men aldrig för högt så länge meddelandena stämmer (D14). Kända begränsningar:
  - Meddelandetexterna kommer från OSRS Wiki och ska bekräftas i spelet (TESTGUIDE §19).
  - Mer än ett föremål per handling (t.ex. dubbla stockar) räknas som ett.
  - En forestry basket som samlar upplockade stockar räknas inte, eftersom det inte ger XP.
  - Infernal axe ger Firemaking-XP för varje stock, så korgen glöms hela tiden och måste kontrolleras igen. Det ändras inte nu.
  - All Smithing-XP glömmer coal bagen, även smide vid städ. Smide och smältning går inte att skilja säkert: båda ger bara Smithing-XP, och smältning kan också ske via Superheat Item och Blast Furnace utan klick på en ugn.
  - Klick som inte är ofarliga (t.ex. bön eller en dialog efter level-up) kan göra att något som samlas inom tre tick dras av från förvaringen.
  - Öppnas banken första gången efter en Check dras bankens innehåll av från förvaringen, som tidigare.

### D45. Manuell granskning hellre än mindre kod (issue #23)
- **Beslut:**
  1. Vi godtar att Plugin Hub granskar pluginet manuellt när det är över botens gräns på 200 000 tokens. Koden krymps inte på bekostnad av läsbarheten.
  2. Star-importer, borttagna radbrytningar, kortare namn och liknande knep används inte för att minska siffran.
  3. Storleken mäts före varje release med `scripts/measure_tokens.py --base <förra taggen>`, och summan och den största ökningen per paket står i release-PR:en (PROCESS.md, Release).
- **Ersatt:** punkt 1 och 2 gäller inte längre, se D49. Punkt 3 och mätmetoden gäller fortfarande.
- **Mätningen:** kommentarer tas bort och resten delas i lexem (delar av namn, tal, skiljetecken, radbrytningar). Summan delas med en faktor som är kalibrerad mot botens 208 000 för 1.3.0 (`dc57e97`). Mot sju andra plugins som boten mätt hamnar sex inom −2 % till +0,1 % av botens siffra; shortest-path avviker med −12 %. Felmarginalen för vår kod är ungefär ±2 %. Skillnaden mellan två versioner är säkrare än den absoluta siffran.
- **Datum:** 2026-12-21
- **Varför:** Botens 208 000 gällde 1.3.0, inte 1.2.0 (cirka 189 000). Att nå 180 000 skulle kräva star-importer (cirka 9 000) och större omskrivningar av dialogerna och template-formatet, med risk för ändrat beteende. Manuell granskning tar längre tid men avvisar inte pluginet.
- **Konsekvens:** Releaser över 200 000 får vänta på manuell granskning. Mätningen är en uppskattning; ändras botens metod måste faktorn kalibreras om mot en ny siffra från boten.

### D46. Forestry basket blir känd genom tömning (issue #24)
- **Beslut:**
  1. **Undervalen känns igen** på option och tomt target: Fill › *Log basket* (option `Log basket`) räknas som Fill på `LOG_BASKET`, och View › *Empty basket* (option `Empty basket`) som en tömning. Texten "Log basket" är också förvaringens namn, så klicket måste dessutom ha en forestry basket som `itemId` eller ske medan en forestry basket bärs eller ligger i inventory (läst vid förra ticket). Klicket loggas med `log.debug` (option, itemId, param1), så att igenkänningen kan skärpas efter testet i spelet.
  2. **"You empty your basket."** inom fem tick efter View › Empty basket gör korgen **känd som tom**, på samma sätt som "The basket is empty" (D44.4). Det som samlas därefter räknas enligt D44. Stockarna som töms ut ligger i inventory och räknas där; korgen glöms vid klicket, så de varken räknas dubbelt eller dras av. Utan klicket strax innan glömmer svaret korgen som förut, så en vanlig log basket beter sig som tidigare.
  3. **"View"** är ett ofarligt menyval på förvaringen. `You have no logs that can be stored in the basket.` ändrar ingenting.
  4. **Fill via en dialog.** Vänsterklick Fill på en forestry basket öppnar en alternativdialog, och valet där kommer som Continue på `InterfaceID.Chatmenu.OPTIONS`. Ett sådant val efter en Fill på en förvaring, utan andra klick emellan, väntar in flytten på nytt i stället för att räknas som ett okänt klick (D44.1). Det gäller alla förvaringar. Ökningar i inventory dras fortfarande av i tre tick, som efter andra Continue-klick.
  5. **Bankens Empty containers** (`You empty all of your containers …`) gör förvaringar som bars eller låg i inventory vid förra ticket **kända som tomma** i stället för att glömma dem, så att det som samlas efter ett bankbesök räknas direkt. Förvaringar som inte bärs glöms som förut.
  6. **Tipset** blir *"Empty your forestry basket once (View > Empty basket) to count what it gathers."* när en forestry basket bärs eller ligger i inventory och innehållet är okänt (`GameData.getStoragesWithoutCheck`).
- **Datum:** 2026-12-21
- **Varför:** Forestry basket har inget Check, så innehållet blev aldrig känt och D44 räknade aldrig det korgen samlade. Undervalen kom som okända klick, och tömningssvaret glömde korgen. I testet i spelet 2026-12-21 fylldes korgen via dialogen, och Continue rensade den väntande fyllningen, så stocken försvann ur räkningen.
- **Konsekvens:** Kända begränsningar, där antalet blir för lågt men aldrig för högt (D14):
  - Töms korgen bara delvis (fullt inventory) och svaret är detsamma, räknas resten inte förrän korgen töms igen.
  - Fill med okänt innehåll gör korgen känd med bara det som flyttades (som Fill på vanlig korg, D22), så tipset försvinner fast det gamla innehållet inte räknas.
  - Ligger forestry basket i banken visas det vanliga tipset om Check.
  - Blir något kvar efter Empty containers (t.ex. full bank, eller om en buren förvaring inte töms) räknas det inte förrän förvaringen töms eller kontrolleras igen.
  - Bärs både en vanlig log basket och en forestry basket räknas de som en förvaring, som tidigare.

### D47. Dölj klara gäller också rötter på kartan (issue #25)
- **Beslut:**
  1. Med kartans **Hide completed** döljs en rot som är klar och där allt under den, oavsett utfällning, också är klart. Det gäller både kartan med **All goals** och rullgardinen **Show**. En klar rot med något oklart mål under sig visas, så att vägen dit finns kvar. Regeln finns på ett ställe, `map/MapRoots`, och används av både `MapGraph` och `GoalMapWindow`, så att kartan och Show alltid är överens.
  2. Vyns rot (`MapView.rootId`) styr vad som är valt i Show. Döljs den valda roten väljs nästa rot som visas efter den i trädets ordning, annars **All goals**. En rot som tagits bort ger första rot som visas, som tidigare. Byter kartan rot på det sättet anpassas den till fönstret, som vid ett eget val.
  3. **Show on map** på ett klart mål stänger av Hide completed som tidigare (D11), så att målet och dess rot syns.
  4. Är allt dolt visar kartan texten *All goals completed* i stället för en tom yta.
  5. Panelens träd ändras inte. `MapLayoutCache` behövde ingen ändring: vyn (med Hide completed) och revisionen, som räknas upp när ett mål klaras, ingår redan i cachenyckeln.
- **Datum:** 2026-12-21
- **Varför:** Rötter visades alltid, så att kartan aldrig skulle bli tom. Egna mål ligger oftast på toppnivå, så klara mål låg kvar på kartan och i Show och gjorde det svårt att hitta de som inte är klara.
- **Konsekvens:** Kartan kan vara tom; då visas en text. Show kan innehålla bara **All goals**.

### D48. Listorna i sidopanelen följer vyportens bredd (issue #26)
- **Beslut:**
  1. Listorna i Active, Ready och Completed ligger i `ViewportWidthPanel`, som är `Scrollable` och alltid exakt lika bred som vyporten. En rad kan därför aldrig bli bredare än panelen, oavsett vad den önskar.
  2. Radtexter i HTML får ingen fast CSS-bredd (`width:Npx`). De ligger i `WrappingLabel`, som radbryts efter den bredd raden faktiskt får och räknar om höjden när bredden ändras. Bredden som anges är bara en önskan innan första layouten.
  3. Titlar och *in …* radbryts som förut. Enradstext i Completed (datum, *Got it at …*) kortas med "…" av Swing och har hela texten som tooltip. På ≈-datum följs den av förklaringen.
  4. `ViewportWidthPanel` loggar med `log.debug` när listans önskade bredd är större än vyporten, så att det syns om en rad fortfarande vill vara för bred.
- **Datum:** 2026-12-21
- **Varför:** Swing skalar CSS-pixlar med 1,3, så `width:140px` blev 182 px. Varje rad i Completed blev 221 px och varje rad i Active 227 px, i en vyport som är 205 px vid `PluginPanel.PANEL_WIDTH`. Listans behållare var en vanlig `JPanel`, och då lägger `JViewport` ut den i önskad bredd även när den horisontella rullningslisten är avstängd. Raderna stack alltså ut bakom vyporten. I klienten syntes det som rader utanför panelen.
- **Konsekvens:** Titlarnas radbrytning beror på panelens bredd i stället för en fast bredd. Med smalare panel blir raderna högre, inte bredare. Ett ord som är bredare än raden kan inte brytas och klipps vid kanten.

### D49. Under 200 000 tokens är ett krav (issue #27)
- **Beslut:** Ersätter punkt 1 och 2 i D45.
  1. En release ska ligga **under 200 000 tokens** enligt `scripts/measure_tokens.py`. Ligger den över släpps den inte. Mätningen har en felmarginal på ungefär ±2 %, så sikta på högst cirka 195 000.
  2. **Kodstil i `src/main/java`:** wildcard-importer när en fil importerar två eller fler typer från samma paket, och K&R-klamrar (`{`, `else`, `catch` och `finally` på samma rad som det som står före). Krockar två paket om ett namn importeras den typ som avses uttryckligen, t.ex. `java.util.List` bredvid `java.awt.*`. Testerna behåller sin stil, eftersom de inte räknas.
  3. Koden krymps annars genom struktur: Lombok för getters, setters och konstruktorer som bara tilldelar fält, RuneLites egna hjälpare, data i resurser och gemensamma byggstenar. Namn kortas inte, och rader och satser slås inte ihop för mätningens skull. Kommentarer räknas inte och ska vara kvar.
  4. Data som flyttas till resurser läses med den injicerade `Gson` via `TemplateResources`. Namn och id:n i filen kontrolleras av ett test mot RuneLites konstanter. Föremåls-id:n som är gameval-konstanter i Java ligger kvar där.
- **Datum:** 2026-12-22
- **Varför:** Granskaren av 1.3.1 (runelite/plugin-hub, PR 22834) mätte cirka 209 000 tokens och kräver under 200 000. Granskaren föreslog själv Lombok, wildcard-importer, RuneLites hjälpare, data i resurser och K&R-klamrar. Vår egen mätning gav 208 930 för samma version.
- **Konsekvens:** `main` gick från 210 745 till 189 380 tokens utan ändrat beteende: omstruktureringen gav −6 196, wildcard-importerna −11 430 och klamrarna −3 739. Det lämnar cirka 10 000 tokens till nya funktioner innan mer måste struktureras om. En wildcard-import kan krocka om RuneLite får en ny klass med samma namn som en annan; då slutar bygget att gå igenom, och en uttrycklig import löser det. `git blame` för flyttade rader kräver `-w` eller `--ignore-rev` på de två mekaniska commitarna.

### D50. Gem sack och de mindre gem-påsarna (issue #29)
- **Beslut:**
  1. **Tre typer för gems:** `GEM_BAG` som förut, `GEM_POUCH` för pouch, satchel och tote, och `GEM_SACK`. Man bär bara en av pouch, satchel och tote, och de skiljer sig bara i rymd (5, 10 eller 20 av varje), som avgörs av vilken som bärs. Byts den mot en annan storlek glöms innehållet, eftersom det är okänt vad som följer med vid uppgraderingen.
  2. **Svaret på Check** läses bara efter ett klick på Check på en gem-förvaring. Varje rad måste helt bestå av par som `Opal: 3`, i valfri ordning, singular eller plural. Raderna samlas, och innehållet blir känt först när **alla** sorter förvaringen rymmer har kommit. Kommer samma sort två gånger, en sort som inte hör dit, fler än vad som får plats, eller uteblir en rad i fem tick, är innehållet okänt.
  3. **Okända svar loggas** med `log.debug`: varje meddelande som inte känns igen medan svaret på Check väntas, oformaterat och med förvaringens typ, även när det inte nämner förvaringen. Det gäller alla förvaringar.
  4. **"gem bag" i ett tomt- eller tömningsmeddelande** gäller den gem-förvaring spelaren senast kontrollerade eller tömde. Enligt pluginet GP Per Hour skriver spelet "gem bag" för alla storlekar.
  5. **Insamling:** ett fynd räknas i en förvaring, den öppna som kan innehålla föremålet. Opal, jade och red topaz hör därför till den mindre påsen och övriga till gem bag. För de nya förvaringarna räknas också `You just mined a …` från gem rocks. Gem bag räknar bara `You just found a …`, som tidigare.
  6. **Uppgradering till gem sack:** gem bag och tote bärs inte längre, så deras innehåll glöms vid samma tick. Säcken är okänd tills Check.
  7. **Tipset om Check** visas en gång: *"gem bag or gem sack"* respektive *"gem pouch, satchel, tote or sack"*, och försvinner när påsen eller säcken är känd.
  8. **Silklined herb sack:** rubriken `You look in your silklined herb sack and see:` och `The silklined herb sack is empty.` tolkas. En herb sack som svarar med rubriken och sedan att den är tom blir känd som tom i stället för okänd.
- **Datum:** 2026-12-23
- **Varför:** En typ per påse hade krävt mer kod utan nytta, och en gemensam typ för alla gems hade inte kunnat räkna gem bag och tote samtidigt. Klara mål öppnas aldrig igen (D14), så ett halvt eller oklart svar får aldrig räknas.
- **Belägg:** inget är bekräftat i spelet av oss.
  - Check-svaret (`Opal: 1 / Jade: 2 / Red Topaz: 3`, för säcken följt av gem bagens rader) kommer från källkoden i två hub-plugins, GP Per Hour och GIM hub. `You just mined a piece of Jade!` och att tomt-meddelandet säger "gem bag" kommer bara från GP Per Hour.
  - Silklined-texterna och att alla fyra töms av bankens Empty containers kommer från OSRS Wiki.
- **Konsekvens:** Antalet kan vara för lågt tills nästa Check:
  - Gems från stöld, kistor och marken räknas inte i en öppen påse, eftersom de inte ger Mining-XP.
  - En delvis tömning (`Left in bag: …`) gör innehållet okänt, som för gem bag.
  - Inget sparas mellan inloggningar (D22.7), så sparformatet är oförändrat.

### D51. Tydligare popup och ljud för ett helt huvudmål (issue #30)
- **Beslut:** Kompletterar D1 och D2.
  1. **En enda popup** när ett huvudmål (rotmål) med delmål blir klart, även när sista delmålet klaras samtidigt. Den har rubriken *"Main goal completed!"* i dubbel storlek, dubbel guldram, detaljraden *"23/23 sub-goals done"* och visas 3 sekunder längre än `popupDuration`. "(+N sub-goals)" skrivs inte ut för den.
  2. **Räkningen är panelens:** direkta delmål (`GoalEvaluator.aggregateProgress`). Ett huvudmål med eget krav kan bli klart före sina delmål; då visas det verkliga antalet, t.ex. *"12/14 sub-goals done"*.
  3. **Ett rotmål utan delmål** behåller den vanliga popupen, rubriken och visningstiden, men har huvudmålets ljud. Det är inget avklarat projekt. Fördröjningen i punkt 5 och platsen i kön i punkt 4 gäller också det.
  4. **Kön:** rotmål går före väntande delmål, i den ordning de kom, men avbryter inte notisen som visas. Är kön full flyttas det sista delmålet till "+N more". Ett rotmål hamnar där bara när kön är full av rotmål.
  5. **Ljudet** för rotmål spelas en sekund efter att popupen börjat visas, delmålens direkt. Tiden är en egen tidsstämpel i `PopupNotice`, så musen över popupen varken stoppar eller upprepar ljudet.
  6. **Loggning** med `log.debug`: när notisen läggs i kön (mål-id, rot, ljud-id) och när ljudet spelas (ljud-id, mål-id och spelets volym för ljudeffekter).
  7. **Räknarmål och tysta delmål:** ett räknarmål som blev klart annonseras bara om något av dess nyss klara delmål gör det. Tidigare räckte det att ett helt annat mål klarades i samma tick. Har det blivit klart via `doneWhen` gäller den gamla regeln.
- **Datum:** 2026-12-25
- **Varför:** Popupen för *Collection log: Forestry* (23/23) såg ut som en delmålspopup, och produktägaren uppfattade att huvudmålets ljud uteblev. Två popuper efter varandra hade varit fler avbrott för samma händelse.
- **Belägg:** Enligt koden begärdes huvudmålets ljud (Fanfare, 2930) en gång i det fallet, om inställningarna var standard. Varför det inte hördes är **inte fastställt**. Att spelets eget ljud dolde det är ett antagande. Loggraderna i punkt 6 finns för att kunna avgöra det.
- **Konsekvens:** Inga nya inställningar. Delmålspopuper är oförändrade. Ett väntande delmål kan visas efter sitt huvudmål och då med antalet från när det klarades.

### D52. Äventyrsdagboken är borttagen (issue #31)
- **Beslut:** Ersätter D36–D40, D42 och D43. D41 gäller fortfarande.
  1. Dagboken tas bort helt: fönstret, knappen **Journal** i Completed-fliken, texterna och insamlingen av milstolpar.
  2. Det som redan sparats ligger kvar. Nycklarna `adventureJournal` och `adventureJournalCorruptBackup` läses, skrivs och raderas inte, och namnen används inte till något annat.
  3. Målfilens schemaversion ändras inte, eftersom dagboken hade en egen fil (D40).
- **Datum:** 2026-12-27
- **Varför:** Dagboken används lite och kostade ungefär 15 000 tokens av de 200 000 som Plugin Hub tillåter (D49). Utrymmet behövs till nya funktioner.
- **Konsekvens:**
  - Koden finns i taggen `v1.3.2`. Ett eventuellt återinförande följs i issue #31.
  - Medan dagboken är borta samlas inget in. Återinförs den jämförs kontot med det senast sparade läget, och det som hänt däremellan berättas som upptäckt, utan dag (D37).
  - Den dolda config-posten `journalWindowBounds` är borttagen. Ett sparat värde ligger kvar oanvänt.
  - Inläsningen av uppgifter ur spelets achievement diaries (`DiaryJournal`) är en annan funktion och är oförändrad.

### D53. Valfritt slutdatum på mål (issue #32)
- **Beslut:**
  1. **Data:** fältet `deadline` på `Goal`, ett datum utan klockslag sparat som `"2026-12-31"`, schemaversion 19. Ett
     oläsligt värde ger ett mål utan datum, aldrig en korrupt fil. Datumet gäller hela dagen i lokal tid: målet är
     försenat först dagen efter, och ett klart mål är aldrig försenat.
  2. **Personligt:** datumet följer inte med vid delning, export eller i egna templates (D10). Import, "Update from
     template" och redigering av andra fält tar aldrig bort ett datum. Ersätter en template ett mål med ett annat tar
     det nya över datumet.
  3. **Sätts** i måldialogen, i template-dialogen (på templatens huvudmål) och med **Set deadline...** i målmenyn. Finns
     templatens huvudmål redan behåller det sitt datum. Med questets krav som delmål får bara questet datumet. Quick
     add är oförändrad. Passerat datum, och ett delmål med senare datum än ett mål ovanför, påpekas men hindras inte.
  4. **Active** grupperas efter rotmålens egna datum: Overdue, ett datum i taget, No deadline och Completed. Det är
     bara en vy: `rootIds` ändras aldrig av grupperingen, och ihopfällda grupper sparas inte (som D33). Flytta, dra och
     "Make sub-goal of goal above" gäller mål med samma datum. I Overdue, som sorteras efter datum, byter därför bara
     mål med samma datum plats. Har inget mål på någon nivå ett datum är listan som förut.
  5. **Ready och Next goals** har närmast *gällande* datum först: det tidigaste av målets eget och datumen på alla oklara
     mål ovanför, via alla föräldrar (`Deadlines.effective`). Sorteringen ligger i `ReadyGoals` (D30), så fliken, overlayn
     och kartans markering är alltid överens.
  6. **Kartan** kan visa bara huvudmål som har ett visst datum själva eller på något delmål. **Show** följer samma
     urval (`MapRoots`, D47). Ett valt datum börjar med **All goals**. Med Hide completed räknas bara oklara mål.
     **Show on map** och sökning stänger av filtret när det döljer målet.
  7. **Färgerna** är orange från tre dagar före till och med dagen och rött efter den, och texten säger alltid samma sak.
     Inga popupar, ljud eller chattmeddelanden.
- **Datum:** 2026-12-27
- **Varför:** Datumet ska hjälpa till att välja vad som är viktigast nu utan att ta över den ordning spelaren själv har
  valt, och utan att märkas för den som inte använder det.
- **Konsekvens:**
  - Äldre versioner av pluginet öppnar målfilen skrivskyddat.
  - Räcker det att ett delmål har ett datum får Active rubriker, och målen utan eget datum hamnar under No deadline.
  - Dagens datum kontrolleras var 30:e sekund, och vyerna ritas om bara när dagen bytts (D16).

### D54. En färgskala efter andelen klar, och procent på nivåmål (issue #33)
- **Beslut:**
  1. Färgen följer andelen klar: orange `230,150,30` till och med 50 %, linjärt till gult `214,190,40` vid 75 % och
     linjärt till dämpat grönt `128,168,62` vid 100 %. `ColorScheme.PROGRESS_COMPLETE_COLOR` används bara när målet är
     klart. Är siffrorna uppfyllda men målet öppet, t.ex. ett räknarmål med eget krav, blir det dämpat grönt.
  2. Skalan finns bara i `ui/ProgressColors` och används av raderna i Active och Ready, kartan, fästa mål och
     `NextGoalOverlay`. Summeringsstapeln högst upp i panelen följer inte skalan.
  3. Nivåmål visar procent, `83/90 (50%)`: samma andel XP som stapelns längd, avrundad nedåt och högst 99 %. Klara mål
     och andra måltyper visar ingen procent. Infoboxarnas korta text är oförändrad.
  4. `GoalProgress.getLabel()` är fortfarande `83/90`; `labelWithPercent()` lägger till procenten. Får den inte plats
     visas etiketten utan procent: i raderna på djupa delmål, i fästa mål och Next goals när titeln behöver platsen.
     I sidopanelens rader finns den då i hover-texten.
  5. Text i radernas staplar är vit med svart kontur runt om i stället för RuneLites skugga åt ett håll.
- **Datum:** 2026-12-27
- **Varför:** Texten visar nivåer men längden XP, så `83/90` är halvfull. Enskilda mål var dessutom orange tills de var
  klara, medan räknarmål var gröna redan från 75 %. Vit text på gult gick inte att läsa med bara skuggan.
- **Konsekvens:** Färgerna räknas ut en gång i en tabell, så att inget skapas per bildruta. Kartans signatur innehåller
  färgen, eftersom den kan ändras medan texten är densamma. Exakt vid nivå 83 visar ett 90-mål 49 %, eftersom det är
  strax under hälften av XP:n.

### D55. Empty containers i en deposit box räknas direkt (issue #34)
- **Beslut:**
  1. Vid klick på **Empty containers** i `BANK_DEPOSITBOX` behålls det kända innehållet i räkningen tills svaret kommer.
     Det ligger då antingen i förvaringen eller i banken, så totalen är rätt hela tiden.
  2. Kommer exakt `You empty all of your containers into the bank.` inom fem tick läggs innehållet i de förvaringar som
     ligger i **inventory** till i bankcachen när ticket är slut, och alla förvaringar man har med sig blir kända som tomma (D46.5).
     Det som bärs i **utrustningen** (t.ex. log basket) räknas först när banken öppnas: att knappen tömmer det även i
     en deposit box är inte bekräftat, och vore det fel skulle nästa Check räkna samma föremål en gång till.
  3. Inget läggs till, och allt innehåll glöms, om svaret uteblir eller om något annat händer först: ett annat klick, död,
     utloggning, tappad anslutning, profilbyte, XP i en skill som förbrukar innehåll (D22.3), att banken
     öppnas eller **något annat spelmeddelande** före svaret eller i samma tick. Ett nytt klick på samma knapp väntar
     bara om, och dess svar `Your containers are already empty.` stör inte en tömning som redan bekräftats.
  4. **Bara sorter som redan har en plats i bankcachen läggs till**, för de får alltid plats. En ny sort räknas först när
     banken öppnas.
  5. **Plank sack** hade samma fel. Där läggs det till som försvunnit ur varbitarna mellan klicket och svaret, även nya
     sorter, eftersom det som inte fick plats syns kvar i säcken. **Rune pouch** töms inte av knappen enligt OSRS Wiki
     och är oförändrad.
  6. Den vanliga banken fungerar som förut. Dess verkliga innehåll ersätter cachen när den öppnas (D17).
- **Datum:** 2026-12-27
- **Varför:** Klicket glömde innehållet och bankcachen fick inget, så antalet sjönk tills banken öppnades. Klara mål öppnas
  aldrig igen (D14), och vad spelet skriver när banken är full eller har bank fillers är inte känt, så en delvis tömning
  går inte säkert att skilja från en full på texten. Därav punkt 3 och 4.
- **Belägg:** svaret vid full tömning är sett i spelet (2026-12-27). För enskild Empty finns `Your bank could not hold your
  fish.` i pluginet Runewarden, men ingen källa säger vad Empty containers skriver då. Att plank sack töms av
  knappen kommer från OSRS Wiki. Båda ska bekräftas i spelet (TESTGUIDE §29).
- **Konsekvens:** Antalet kan vara för lågt tills banken öppnas: för nya sorter, för förvaringar i utrustningen, om ett annat
  meddelande råkar komma samtidigt, om man klickar vidare innan svaret kommit, och om banken aldrig öppnats med pluginet på. Orsaken
  loggas med `log.debug`. Punkt 4 utgår från banken som den såg ut när pluginet senast läste den.
