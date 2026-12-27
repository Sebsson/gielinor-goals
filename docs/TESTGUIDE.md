# Testguide – Gielinor Goals

Manuell testning i spelet. Knapp- och menynamn är skrivna exakt som i pluginet (engelska).
"⋮" betyder radens knapp **More options** (eller högerklick på raden).

Kryssa i medan du testar. Skriv en issue med mallarna längst ner för allt som inte stämmer.

---

## 0. Förberedelser

- [ ] **Backup av sparfilen.** Målen sparas i RuneLites config, grupp `gielinorgoals`, per RS-profil
      (nyckeln `goals`). Egna templates ligger globalt (`customTemplates`). Filerna finns i
      `%USERPROFILE%\.runelite\profiles2\` (en `.properties`-fil per RuneLite-profil). Kopiera hela mappen.
- [ ] **Backup i pluginet också:** panelen → **Import and export goals** → **Export all goals...** →
      **Save as file...**. Då har du en `GG1:`-sträng att importera om något går fel.
- [ ] Stäng alla RuneLite-klienter. Starta dev-klienten från repots rot:
      ```powershell
      ./gradlew run
      ```
- [ ] Logga in med Jagex-kontot enligt
      [Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts)
      (dev-klienten behöver `--insecure-write-credentials` från den vanliga launchern en gång).
- [ ] Öppna banken en gång, så att föremål i banken räknas (panelen visar annars
      *"Open your bank once so banked items are counted."*).

---

## 1. Mål och kravtyper

- [ ] Skriv en titel i **Quick add, press Enter** och tryck Enter → ett manuellt mål läggs till som rot.
- [ ] **Add goal...** → **What kind of goal?** Testa varje typ:
  - [ ] **Skill level**: välj skill och nivå under din nivå → målet klaras direkt och tyst (redan uppfyllt när det lades till).
  - [ ] **Skill XP** med **Count XP gained from now** → progress startar på 0 och ökar när du tränar.
  - [ ] **Item**: sök t.ex. ett föremål du har i banken. Testa **Also count variants (e.g. charged/uncharged)**.
  - [ ] **Quest**, med och utan **Add the quest's requirements as sub-goals**.
  - [ ] **Achievement diary**, **Combat achievement** (listorna döljer det du redan gjort när du är inloggad).
  - [ ] **Total level**, **Combat level**, **Quest points**.
  - [ ] **Collection log item**, **Collection log slots** (se §16).
  - [ ] **Kill count**, **Activity points**, **Manual** (se §5–6).
- [ ] ⋮ → **Add sub-goal**, **Edit goal**, **Delete goal**, **Move up**/**Move down**,
      **Make sub-goal of goal above**, **Move out one level**.
- [ ] ⋮ → **Mark as done** / **Mark as not done** på ett manuellt mål.
- [ ] Föremål i rune pouchen och i equipment räknas till item-mål.
- [ ] Ett klart item-mål blir **inte** ogjort när du gör av med föremålet.
- [ ] **Collapse all** fäller ihop alla mål med delmål; **Hide completed** döljer klara.

**Kända begränsningar:** bank och seed vault räknas från senast de var öppna. Ett klart mål avbockas
aldrig automatiskt.

**Utforskande frågor:** Hittade du rätt kravtyp direkt? Var det tydligt vad "Skill XP" mäter? Saknades någon kravtyp?

---

## 2. Popup och ljud

- [ ] Klara ett **delmål** (t.ex. ett skill-mål en nivå över din) → popup högst upp i mitten och
      **Sub-goal sound** spelas.
- [ ] Klara ett **rotmål** → **Main goal sound**. Har det delmål ser popupen annorlunda ut, se §26.
- [ ] Håll musen över popupen → den stannar kvar.
- [ ] Klara ett mål och dess förälder samtidigt (förälder med ett enda delmål) → bara **en** popup, förälderns.
- [ ] **Mark as done** för hand → ingen popup.
- [ ] Logga ut, klara inget, logga in → ingen popup för redan klara mål.
- [ ] Config **Popup**: **All goals** / **Only main goals** / **Off**. **Popup duration**, **Play sound**.
- [ ] **Chat message on completion** ger ett chattmeddelande.

**Kända begränsningar:** mål som klaras de första sekunderna efter inloggning räknas som offline (ingen popup, ≈-datum).

**Utforskande frågor:** Kändes popupen belönande eller störande? Var ljuden lagom? Rätt antal popups vid stora templates?

---

## 3. Completed

- [ ] Fliken **Completed** visar klara mål; klara mål ligger kvar nedtonade i **Active**.
- [ ] **Sort by completion date**: **Newest first** / **Oldest first**.
- [ ] **Show only one kind of goal**, **Only main goals**, **Hide sub-goals**.
- [ ] Mål som var klara när de lades till visas som ≈ / *"Completed before tracking / found at login"*.
- [ ] Hover visar "tog X dagar" när båda datumen finns. Config **Show time to complete** stänger av det.
- [ ] **Show in tree** hoppar till målet i Active. **Open on wiki** öppnar wikin.
- [ ] **Mark as not done** på ett mål som fortfarande är uppfyllt → texten *"(still met in game)"*.

**Utforskande frågor:** Är det tydligt att Completed är en logg och att målen finns kvar? Är ≈-datumen begripliga?

---

## 4. Delade mål och aggregat

- [ ] ⋮ → **Link to another goal...** → välj ett mål → det visas under båda föräldrarna.
- [ ] Hover visar **Also under:** med den andra föräldern.
- [ ] Klara det delade målet → klart under båda.
- [ ] ⋮ → **Remove from …** tar bort kopplingen bara under den föräldern; **Delete goal** tar bort målet överallt.
- [ ] ⋮ → **Show as counter** på en förälder → "X/Y", ihopfälld.
- [ ] Aggregat utan eget krav klaras när alla direkta delmål är klara.
- [ ] Lägg till två templates som delar en quest → *"You already have this goal; it is linked in instead of copied"*.

**Utforskande frågor:** Förstod du skillnaden mellan Remove och Delete? Blev det rörigt med samma mål på flera ställen?

---

## 5. Kill count och räknare

- [ ] **Add goal...** → **Kill count** → sök en boss → *"Fetched from the hiscores after you add the goal."* → värdet fylls i.
- [ ] Döda bossen → KC från chattmeddelandet uppdaterar räknaren (vinner över hiscores).
- [ ] **Other NPC (by name)...** (t.ex. en vanlig NPC) → räknas upp ett per loot.
- [ ] **Manual counter...** → radens **Count one more** / **Count one less** och ⋮ → **Set value...**.
- [ ] Två mål på samma boss läser samma räknare.
- [ ] Config **Fetch from hiscores** av → inget hämtas.

**Kända begränsningar:** NPC-KC räknas bara från att målet skapas. Hiscores kräver rank och hämtas
högst var tionde minut efter inloggning (30 s efter ett nytt KC-mål).

**Utforskande frågor:** Var startvärdet rätt? Märktes det var värdet kom ifrån?

---

## 6. Poäng

- [ ] **Add goal...** → **Activity points** → t.ex. Slayer points → nuvarande värde visas.
- [ ] Värdet uppdateras när poängen ändras i spelet.

**Utforskande frågor:** Saknas någon aktivitet med poäng?

---

## 7. Torrhetsmätare

- [ ] Item-mål med **Drops from (optional, shows how dry you are)** och **Drop rate: 1 in** → raden visar hur torr du är.
- [ ] Mål på flera föremål (t.ex. 4 shards) räknas om till antal drops.
- [ ] Templates med raids visar ungefärlig rate med förklaring.
- [ ] När målet klaras sparas KC:n då det klarades.

**Utforskande frågor:** Var torrhetstexten begriplig? Motiverande eller deprimerande?

---

## 8. Templates

- [ ] **Add from template...** → sök med **Search templates and tags**, bläddra i kategorier.
- [ ] **Genererade:** Quest cape (inga miniquests), Achievement diary cape, Max cape, Base level, skill-stegar, CA, quest-serier.
- [ ] **Show full quest chains** på/av ändrar förhandsvisningen.
- [ ] **Preview**: avbocka en gren (*"Untick to leave out the whole template"*) → den kommer inte med.
- [ ] **Handplockade:** t.ex. Fire cape, Barrows gloves, Graceful, en raid.
- [ ] **Paket:** early/mid/late ironman, All capes → delar kopplas ihop, inga dubbletter.
- [ ] **Add as goals** → målen läggs till under en ny rot.
- [ ] **Egna:** ⋮ → **Save as template...** → finns i dialogen; **Edit name, description and tags...**,
      **Duplicate**, **Delete...**. Logga in på ett annat konto → den egna templaten finns kvar.
- [ ] **Uppdatering:** ⋮ → **Update from template...** → *"This goal is up to date with its template."*
      eller listorna **New in the template** / **No longer in the template** / **Changed in the template** → **Update**.
- [ ] **Open on wiki** finns på mål från templates.

**Kända begränsningar:** handplockad data är inte verifierad än (se `template-verification.md`, issue #16).
Inga wield-krav.

**Utforskande frågor:** Hittade du det du letade efter? Blev träden för stora? Saknades någon template?

---

## 9. Export och import

- [ ] ⋮ → **Export goal** → **Copy share string** / **Save as file...**.
- [ ] **Import and export goals** → **Export all goals...**.
- [ ] **Import...** → klistra in strängen eller **Choose file...** → **Next** → **Import** → målen läggs till
      och befintliga mål ersätts aldrig.
- [ ] Exporterade mål har inga klar-status, datum eller räknarvärden.
- [ ] Klistra in skräptext → begripligt fel, inget importeras.
- [ ] I template-dialogen: **Share template** och import av en template-sträng.

**Utforskande frågor:** Var det tydligt vad som skulle hända vid import? Saknade du "ersätt allt"?

---

## 10. Karta

- [ ] **Map** (eller ⋮ → **Show on map**) öppnar fönstret *"Gielinor Goals - Map"*.
- [ ] **Which goal to map**: en rot åt gången som standard, **All goals** visar allt.
- [ ] Rötter överst; delade mål ritas en gång med flera kanter.
- [ ] Aggregat är ihopfällda; fäll ut på kartan → panelen ändras inte.
- [ ] **Hide completed**, **Fit to window**, **Search, press Enter** (Enter igen = nästa träff).
- [ ] Klicka på en nod → detaljer (**Progress**, **Part of**, **Note**, **Edit**, **Open on wiki**).
- [ ] Klara ett mål med kartan öppen → noden pulserar. Logga in på ett annat konto → ingen pulsering.
- [ ] Stäng och öppna → fönstret har samma storlek och plats.

**Utforskande frågor:** Gav kartan överblick? Var stora kartor läsbara? Används den, eller är panelen nog?

---

## 11. Dra och släpp

- [ ] Dra en rad i greppet (*"Drag to change the order"*) bland syskonen → en linje visar platsen, ordningen sparas.
- [ ] Det går inte att släppa under en annan förälder (ingen linje visas).
- [ ] **Esc** under dragning, eller släpp utanför → inget ändras.
- [ ] Dra nära kanten → listan scrollar.
- [ ] Nya ordningen ändrar **Next goals** i overlayn.

**Utforskande frågor:** Hittade du greppet? Saknade du att kunna dra till en annan förälder?

---

## 12. Overlays och config

- [ ] **Show next goals overlay** och **Goals in overlay** (antal).
- [ ] Högerklicka på popupen medan den visas → **Show on map** öppnar kartan på målet. Next goals-overlayn har bara **Configure**.
- [ ] Gå igenom alla config-poster: **Hide completed goals**, **Chat message on completion**,
      Notifications, Completed (**Show time to complete**), Kill count (**Fetch from hiscores**).
- [ ] Stäng av och slå på pluginet → inga popups, inga dubbletter, samma mål.

**Utforskande frågor:** Var standardvärdena rätt? Saknade du någon inställning?

---

## 13. Fästa mål

- [ ] Högerklicka på ett item-mål (t.ex. 5,000 Blood rune) → **Pin to screen**. En nål syns på raden och
      en panel visas i spelet med ikon, titel, "1,240 / 5,000" och progressbar.
- [ ] Crafta runor → siffran och baren uppdateras direkt (nästa tick), utan att panelen öppnas.
- [ ] Fäst ett skill-, ett KC- och ett drop-mål. KC-målet visar "123 / 500 kc", drop-målet en extra
      rad med torrhetsmätaren ("300 kc · 0.6× rate").
- [ ] Fäst från kartan (högerklick på en nod → **Pin to screen**), och lossa där med **Unpin**.
- [ ] Försök fästa ett sjätte mål → meddelande om att högst fem går.
- [ ] Ordning: högerklick på en rad i overlayen → **Move up** / **Move down** / **Unpin**; i panelen
      → **Move up in pinned** / **Move down in pinned**.
- [ ] Dra overlayen (Alt + dra) till en annan plats; den stannar där efter omstart.
- [ ] Config **Pinned goals** → **Show pinned goals as**: **Info boxes** → en infobox per mål med
      procent och detaljer i tooltipen, högerklick → **Unpin**. Tillbaka till **Overlay panel**.
- [ ] Starta om klienten → samma fästa mål i samma ordning.
- [ ] Byt konto/profil → det andra kontots fästa mål (eller inga); inget från förra kontot syns.
- [ ] Klara ett fäst mål med **Unpin completed goals** på → raden visar en bock, pulsar grönt några
      sekunder och försvinner.
- [ ] Samma med inställningen av → raden pulsar och ligger kvar nedtonad med bock. Slå på
      inställningen → raden lossas.
- [ ] Ta bort ett fäst mål → det försvinner från overlayen.
- [ ] Klara mål har inget **Pin to screen** i menyn.
- [ ] Stäng av pluginet → overlay och infoboxar försvinner.

**Utforskande frågor:** Var panelen lagom stor? Saknade du något på raderna (t.ex. ETA)?

---

## 14. Deposit box och lastrum

Produktägaren har testat deposit box i spelet och den fungerar (2026-12-19). **Lastrummet är inte testat i spelet.**

- [ ] Öppna banken. Ha ett item-mål för något du bär. Lämna in **ett enstaka** föremål, en **stack** och
      ett **noterat** föremål i en deposit box → målets antal är oförändrat.
- [ ] **Deposit inventory** och **Deposit worn items** → oförändrat antal. "Bank last seen" ändras inte.
- [ ] Lämna in och tryck Esc direkt → oförändrat antal.
- [ ] Öppna banken efteråt → samma antal, inget räknas dubbelt.
- [ ] Släng ett föremål när deposit box är stängd → antalet sjunker.
- [ ] Gå ombord utan att öppna lastrummet → räknas innehållet redan? Notera svaret.
- [ ] Öppna lastrummet → innehållet räknas. Flytta föremål in och ut → totalen är oförändrad.
- [ ] Gå i land → antalet sjunker, klara mål förblir klara. Gå ombord igen → ingen popup.
- [ ] Byt till en annan båt → bara den båtens lastrum räknas.
- [ ] Om du kan: gå ombord på en annan spelares båt → lastrummet räknas inte.
- [ ] Om båten kapsejsar: den förlorade lasten räknas inte när du går ombord igen.

**Utforskande frågor:** Använde du någon deposit box där antalet ändå sjönk? Var?

---

## 15. Plank sack och förvaringar med Check

Ha ett item-mål för något som varje förvaring innehåller. Målets tooltip ska visa *"Use Check on your … to
count what is in it."* tills du använt Check (inte för plankor), se §19.

**Plank sack**
- [ ] Fyll och töm säcken → målets antal är oförändrat.
- [ ] Lägg säcken med plankor i banken och logga in igen → plankorna räknas fortfarande.
- [ ] Stäng en deposit box och fyll säcken direkt → plankorna räknas bara en gång.

**Varje förvaring du har** (fish barrel, log basket, coal bag, gem bag, herb sack)
- [ ] Logga in → innehållet räknas inte. Använd **Check** → det räknas.
- [ ] Check, sedan **Fill** → antalet är oförändrat direkt. Ny Check → fortfarande samma antal.
- [ ] Logga in och använd **Fill** utan Check → antalet är oförändrat. Check → det som redan låg där tillkommer.
- [ ] Använd ett föremål på förvaringen (**Use**) → antalet är oförändrat.
- [ ] **Fill** och gå eller hugg vidare direkt → antalet är oförändrat.
- [ ] Släng, elda, sälj eller sätt in samma sorts föremål strax efter **Fill** → de räknas inte som kvar i
      förvaringen. Antalet kan då vara för lågt tills nästa Check.
- [ ] **Empty** till inventory → antalet är detsamma som före.
- [ ] Check, öppna banken och töm dit (både på förvaringen och med bankens knapp för att tömma behållare) →
      antalet är detsamma som före.
- [ ] Check, **Empty** i en deposit box → antalet sjunker, och är rätt igen när banken öppnats.
- [ ] Check, lämna annat av samma sort i en deposit box → oförändrat antal.
- [ ] Check, lägg undan förvaringen i banken → innehållet räknas inte längre.
- [ ] Check, logga ut och in → innehållet räknas inte förrän ny Check. Byt värld → det räknas fortfarande.
- [ ] Coal bag: Check och smält en bar med kol ur påsen → kolet räknas inte förrän ny Check.
- [ ] Coal bag: Check, **Empty** med bara några lediga platser → antalet är detsamma som före.
- [ ] Stäng en deposit box, använd direkt **Fill** och sedan Check → inget räknas dubbelt.
- [ ] Log basket: Check och svara **Yes** på att tömma → inget räknas dubbelt.

**Testat i spelet 2026-12-19:** Check på log basket fungerar. Övriga förvaringar är inte bekräftade var för sig.

**Texter att bekräfta.** Räknas innehållet inte efter Check stämmer texten troligen inte. Skriv av den exakt, eller
skicka klientens logg (sök på `CheckedStorages`).

| Förvaring | Väntad text | Var |
|---|---|---|
| Fish barrel | `The barrel contains: 3 x Raw shark, 2 x ...` / `The barrel is empty.` | textruta |
| Log basket | `The basket contains: 3 x Yew logs, 2 x ...` / `The basket is empty.` | textruta |
| Coal bag | `The coal bag contains 27 pieces of coal.` / `... one piece of coal.` / `The coal bag is empty.` | chatt |
| Gem bag | `Sapphires: 5 / Emeralds: 4 / Rubies: 3 / Diamonds: 2 / Dragonstones: 1` | chatt |
| Herb sack | `You look in your herb sack and see:` och en rad per ört: `3 x Grimy ranarr weed` | chatt |

---

## 16. Collection log

Produktägaren har testat i spelet: läsning av den egna loggen, någon annans logg och templaten **Collection log
page** fungerar. **Popupen för ett helt nytt loggföremål är inte bekräftad i spelet** (se "Nya föremål").

Gör §16 i ordning. Använd gärna ett konto där loggen inte har öppnats med pluginet förut.

**Läsning**
- [ ] **Add goal...** → **Collection log item** → sök ett föremål **du har i loggen** → sök även på en sidas
      namn, t.ex. "zulrah". Lägg till ett du har (A), ett du saknar på samma sida (B) och ett på en annan sida (C).
- [ ] Håll musen över målen → *"Not read yet. Open this item's page in your collection log…"*. Inget är klart.
- [ ] Öppna sidan för A och B i loggen → A klaras efter någon sekund **utan popup** och med ≈-datum. B visar
      *"Not in your collection log yet"*. C är fortfarande oläst.
- [ ] Bläddra snabbt mellan många sidor → inget mål för ett föremål du saknar klaras.
- [ ] Klicka på **Search** i loggen → även C blir känt, och alla mål för föremål du har klaras tyst.
- [ ] Lägg till ett mål för något du har loggat men **sålt eller förbrukat** → klart.
- [ ] Logga ut och in, och starta om klienten → det som var läst är fortfarande känt.

**Antal**
- [ ] **Collection log slots** med ett tal strax över ditt → siffran stämmer med loggens rubrik. Är den okänd:
      öppna loggen en gång.
- [ ] Ett tal under ditt → klaras tyst.

**Nya föremål**
- [ ] Få ett nytt föremål i loggen (t.ex. en billig clue- eller bossdrop) med ett mål för det → popup och ljud
      inom ett par sekunder. Antalet går upp ett.
- [ ] Samma sak med spelets besked om nya loggföremål **avstängda** i spelets inställningar.

**Någon annans logg (viktigast)**
- [ ] Gå till någon annans hus och läs deras logg via adventure log. Öppna sidor med föremål **du saknar men de
      har**, och klicka på Search → inga av dina mål klaras, och ditt antal ändras inte.
- [ ] Öppna din egen logg direkt efteråt → dina värden stämmer.

**Templates**
- [ ] **Add from template...** → **Collection log page** → välj en bossida du har öppnat i loggen. Föremål du har
      visas som *✓ done*, och inget kill count-mål är med. Under **Kill count goal** står att 0
      betyder inget mål. Ange ett tal → KC-målet kommer med. Tillbaka till 0 → det försvinner.
- [ ] Välj en sida du **inte** har öppnat → raderna visar *not read yet*, och längst ner står hur du läser den.
      Öppna sidan i loggen medan dialogen är kvar → raderna uppdateras inom någon sekund.
- [ ] Lägg till bossidan → det du har är klart **utan popup**, och räknaren (t.ex. 4/10) stämmer med sidan i loggen.
- [ ] Zulrah-sidan: håll musen över målet för Tanzanite fang när sidan är läst men föremålet saknas → drop rate
      och chans visas. Innan sidan är läst visas ingen mätare.
- [ ] En sida med flera bossar (t.ex. Dagannoth Kings) → inget KC-mål, även om du anger ett tal.
- [ ] Två sidor med ett gemensamt föremål (t.ex. Vorkath och King Black Dragon, Draconic visage) → samma mål ligger
      under båda och klaras på båda ställena.
- [ ] **Hard Treasure Trails** (134 föremål): bläddra i förhandsvisningen, lägg till, fäll ut och fäll ihop → spelet
      hackar inte, och bilderna fylls i efter hand.
- [ ] Ta bort ett föremål ur målet → högerklicka → **Update from template...** → föremålet föreslås igen.
- [ ] **Collection log slots** → ett mål med talet du valde.
- [ ] Välj templaten **innan** du loggat in efter en omstart → den ber dig logga in.

**Övrigt**
- [ ] Öppna wikin från båda måltyperna, fäst dem på skärmen, visa dem på kartan, och exportera/importera dem.
- [ ] Fliken **Completed** → filtret **Collection log**.
- [ ] Byt till ett annat konto → inget från det första kontots logg räknas.

**Kända begränsningar:** loggen måste öppnas av dig; pluginet klickar aldrig åt dig. Delar flera föremål namn
(t.ex. Ancient page) kan ett nytt föremål klaras först när listan med senaste föremål uppdateras eller sidan öppnas.

**Utforskande frågor:** Förstod du tipset om Search? Var det tydligt vad som är oläst och vad som saknas?

---

## 17. Ready-fliken

**Ready-fliken är inte bekräftad i spelet.** Produktägaren kunde inte testa blockerade quests, eftersom kontot har
quest cape. Punkterna om blockerade och påbörjade quests kräver ett konto med quests kvar.

- [ ] Öppna **Ready** med några mål av olika typ → rubriker med antal, rätt grupp, och raden visar
      "in <mål>". Antalet i fliken stämmer, och alla tre flikar får plats på en rad.
- [ ] Lägg till ett quest du saknar en skill för (utan kedja) → det ligger under **Blocked quests**, med
      "Needs 70 Agility". Jämför hover-texten ("you have …") med spelets quest-journal.
- [ ] Lägg till ett quest du har alla krav för → det ligger under **Quests**. Overlayn föreslår det, men
      aldrig det blockerade. Kartans markering visar samma mål.
- [ ] Ett påbörjat quest som du saknar ett krav för (t.ex. startat med en boost) → det ligger under
      **Quests** med "Needs …" och "In progress", och overlayn och kartan kan föreslå det.
- [ ] Ett boostbart krav du inte når → "(boostable)" under **Blocked quests**. Bocka av nivåmålet för
      hand → questet flyttas upp till **Quests**.
- [ ] Klara ett mål som är sista delmålet → föräldern dyker upp i Ready.
- [ ] Nå en nivå som ett blockerat quest saknade → det flyttas upp till **Quests** av sig självt.
- [ ] Sätt in **Quest cape** → bläddra och fäll ihop/ut grupper. Få XP med fliken öppen → inget hackar
      och listan hoppar inte.
- [ ] Högerklicka → samma meny som i Active. Prova **Pin to screen**, **Show on map** och
      **Show in Active**. Dubbelklick på raden hoppar också till målet.
- [ ] Mål för collection loggen → rubriken **Collection log**, mellan **Items** och **Kills**. Håll musen över ett
      mål på en sida du inte har läst → *"Not read yet…"* som i Active, och ingen torrhetsmätare. Öppna sidan i
      loggen → tipset försvinner.
- [ ] Ett föremålsmål för t.ex. coal → hover-texten har samma tips om **Check** som i Active.
- [ ] Lägg till **Hard Treasure Trails** (134 föremål) och öppna Ready → bläddra, fäll ihop och fäll ut. Ett nytt
      loggföremål eller XP med fliken öppen → inget hackar.
- [ ] Ett delat mål visas en gång, med "(+1 more)" och alla föräldrar i hover-texten.
- [ ] Bara blockerade quests kvar → fliken förklarar det, och overlayn visar "No goals ready" med vad
      det första questet behöver.
- [ ] Inga mål respektive alla mål klara → olika texter.
- [ ] Starta klienten utan att logga in, och byt konto → inget från fel konto. Quests sägs inte vara
      kontrollerade innan kontots värden är lästa.

**Utforskande frågor:** Var gruppordningen rätt? Saknade du något på raderna?

---

## 18. Äventyrsdagboken är borttagen (issue #31)

Dagboken togs bort (D52). Numret är kvar, så att övriga avsnitt behåller sina.

- [ ] Fliken **Completed** har ingen knapp **Journal**. Statistiken, filtren, sorteringen och listan ser ut som förut,
      utan tomrum där knappen satt.
- [ ] Logga in på en profil som använt dagboken → alla mål, datum, räknare och inställningar är kvar, och inga fel syns
      i loggen.
- [ ] Öppna en achievement diary i spelet med ett diary-mål i listan → uppgifterna läggs till som delmål och överstrukna
      bockas av, som förut.
- [ ] Nå en skillnivå, klara ett quest eller få ett loggföremål som är ett mål → popup och datum som förut.
- [ ] Ett kill count-mål som klaras av hiscores → ≈-datum i Completed. Ett som klaras av en kill → exakt datum.
- [ ] Slå av och på pluginet med kartan öppen → kartan stängs, och den öppnas på samma plats nästa gång.

## 19. Förvaringar vid insamling (issue #22)

**Debug-loggen.** Dev-klienten (`.\gradlew.bat run`) startar redan med `--debug`, så raderna skrivs i terminalen
och i `%USERPROFILE%\.runelite\logs\client.log` (med några minuters fördröjning). Sök på `CheckedStorages`.
Raderna som behövs för att rätta mönstren:
- `Unknown item in gathering message for …: <text>` – mönstret känns igen, men inte föremålet.
- `… XP with an open … but no known gathering message: [<tickets meddelanden>]` – XP kom men inget känt
  meddelande. Skriv av meddelandet som hör till fångsten.
- `Not counted as gathered into … (<orsak>): <text>` – meddelandet kändes igen men räknades inte.

Ha ett item-mål för det du samlar, och håll musen över det för att se antalet. Börja varje del med **Check**.

**Log basket och forestry basket**
- [ ] Stängd korg med innehåll: hugg några stockar till inventory → antalet ökar med en per stock, och korgens
      innehåll ligger kvar.
- [ ] Stängd, full korg (28): hugg tills inventory är fullt → antalet är 28 + inventory.
- [ ] Öppen korg som inte är full: hugg → antalet ökar med en per stock, ungefär ett tick efter stocken.
- [ ] Öppen korg som är full: hugg → stockarna hamnar i inventory och räknas en gång.
- [ ] Fullt inventory och full korg → antalet stämmer med Check efteråt.
- [ ] Svara **Yes** på att tömma korgen efter Check → antalet är oförändrat.
- [ ] Infernal axe → korgens innehåll slutar räknas (känd begränsning). Det som hamnar i inventory räknas.
- [ ] Hugg utan Check efter inloggning → bara inventory räknas, och tipset om Check syns.
- [ ] **Check** → tipset om Check försvinner. Lägg korgen i banken → tipset kommer tillbaka.
- [ ] Tom korg: Check (`The basket is empty`) → tipset försvinner, och en öppen korg räknar sedan det den samlar.

**Fish barrel**
- [ ] Stängd: fiska → antalet ökar med en per fisk.
- [ ] Öppen: fiska → antalet ökar med en per fisk. Full tunna → fisken räknas en gång i inventory.

**Coal bag**
- [ ] Stängd: bryt kol → antalet ökar. Öppen: bryt kol → antalet ökar tills påsen är full.
- [ ] Smält en bar → påsens innehåll slutar räknas (känd begränsning, även för smide vid städ).

**Gem bag**
- [ ] Öppen: bryt tills en gem hittas → den räknas. Stängd → gemen räknas i inventory.

**Herb sack**
- [ ] Stängd: plocka upp en ört → antalet ökar, och säckens innehåll ligger kvar.
- [ ] Öppen: plocka upp en ört → räknas inte förrän nästa Check (känd begränsning).

**Alla förvaringar: bank**
- [ ] Ta ut och sätt in samma sorts föremål i banken → antalet är oförändrat.
- [ ] Töm förvaringen i banken → antalet är oförändrat.
- [ ] Woodcutting Leprechaun lämnar stockar i banken, öppna banken → stockarna räknas en gång.

**Texter att bekräfta** (skriv av den exakta texten om något inte räknas):

| Förvaring | Väntad text |
|---|---|
| Log basket | `You get some yew logs.` |
| Fish barrel | `You catch a shark!` / `You catch some shrimps.` |
| Coal bag | `You manage to mine some coal.` |
| Gem bag | `You just found a Diamond!` |

## 20. Forestry basket (issue #24)

Ha ett mål för stocken du hugger och håll musen över det. Sök på `CheckedStorages` i debug-loggen (se §19).
Raden `Click without target while a forestry basket is carried: option=…, itemId=…, param1=…` visar
undervalens värden; skriv av dem för Fill › Log basket och View › Empty basket, både buren och i inventory.

**Buren öppen forestry basket**
- [ ] Innan tömning: tipset säger *"Empty your forestry basket once (View > Empty basket) …"*, inte Check.
- [ ] **View › Empty basket** → `You empty your basket.`, stockarna hamnar i inventory och antalet är oförändrat.
      Tipset försvinner.
- [ ] Hugg 5–10 stockar → antalet ökar med en per stock, ungefär ett tick efter stocken.
- [ ] **Fill › Log basket** med stockar i inventory → antalet är oförändrat.
- [ ] Vänsterklick **Fill** → välj i dialogen → antalet är oförändrat, och nästa tömning ger tillbaka stockarna
      utan att de räknas dubbelt.
- [ ] Vänsterklick **Fill**, klicka på marken i stället för att välja i dialogen → inget räknas fel.
- [ ] **Fill › Log basket** utan stockar (`You have no logs that can be stored in the basket.`) → inget ändras.
- [ ] Töm igen → antalet är oförändrat, och stockarna räknas en gång.

**Forestry basket i inventory**
- [ ] Samma steg som ovan, med korgen i inventory i stället för buren.

**Bankens Empty containers**
- [ ] Bär korgen och töm alla behållare i banken (`You empty all of your containers into the bank.`) → tipset
      försvinner, och den första stocken som huggs efteråt räknas.
- [ ] Samma sak med fish barrel, coal bag, gem bag och herb sack i inventory → antalet är oförändrat efter tömningen.

**Kända begränsningar**
- [ ] Töm en full korg med nästan fullt inventory → antalet kan bli för lågt (resten i korgen räknas inte).
      Skriv av chattsvaret.
- [ ] Lägg korgen i banken → det vanliga tipset om Check kommer tillbaka.

**Vanlig log basket (regression)**
- [ ] **Check**, **Fill** och öppen insamling fungerar som i §19.
- [ ] **Empty** → korgen glöms (tipset om Check kommer tillbaka), eftersom den har Check.

## 21. Hide completed på kartan (issue #25)

Öppna kartan med **Map** i panelen. Skapa tre egna mål på toppnivå: *A*, *B* och *C*, i den ordningen.

**Klara mål på toppnivå**
- [ ] Bocka av *B*. Utan **Hide completed** syns *B* på kartan (**All goals**) och i **Show**.
- [ ] Kryssa i **Hide completed** → *B* försvinner från kartan och ur **Show**. Kryssa ur → *B* är tillbaka.
- [ ] Ge *B* ett oklart delmål och kryssa i **Hide completed** → *B* syns, med delmålet under sig.

**Den valda roten blir klar**
- [ ] **Hide completed** ikryssad, välj *A* i **Show** och bocka av *A* → kartan byter till *C* (nästa som visas) och
      anpassas till fönstret.
- [ ] Välj *C* (sista) och bocka av den → kartan byter till **All goals**.
- [ ] Bocka av alla mål → kartan visar *All goals completed* och **Show** har bara **All goals**.
- [ ] Bocka ur ett mål igen → det syns på kartan och i **Show** igen, utan att man behöver stänga fönstret.

**Show on map**
- [ ] **Hide completed** ikryssad: högerklicka på ett klart mål i panelen → **Show on map** → kryssrutan avmarkeras,
      målet syns, är markerat och centrerat, och dess rot är vald i **Show**.

**Regression**
- [ ] Panelens träd ser ut som förut, med och utan **Hide completed** på kartan.
- [ ] Klara delmål under ett oklart mål döljs som förut, och ett klart delmål med oklara delmål under sig syns.
- [ ] Sökfältet och **Fit to window** fungerar som förut.

---

## 22. Rader i sidopanelens bredd (issue #26)

Starta klienten med debug-loggning om det går. Raden *"… list wants N px but the viewport is M px"* betyder att en
lista hade blivit bredare än panelen och att raderna har smalnats av. Notera N och M om den syns.

**Completed med ungefärliga datum**
- [ ] Öppna **Completed** med många collection log-mål som har ≈-datum (gärna samma dag, som *Today (28)*). Inga rader
      sticker ut till höger, inga vita fält syns och den högra kanten är jämn på alla rader.
- [ ] Långa titlar radbryts inom raden. Datumraden kortas med "…" om den är för lång, och hovra visar hela datumet,
      på ≈-rader följt av *Completed before tracking / found at login*.
- [ ] Hovra och högerklicka på olika delar av en rad (titel, *in …*, datum, *Got it at …*) → raden markeras och menyn
      **Show in tree / Open on wiki / Mark as not done** öppnas överallt.
- [ ] Scrolla listan upp och ner, byt flik fram och tillbaka och öppna och stäng kartfönstret → fortfarande inga
      rader utanför panelen.
- [ ] Gör RuneLite-fönstret litet och stort, och växla mellan fast och ändringsbart spelfönster → samma resultat.

**Active och Ready**
- [ ] **Active**: mål med lång titel på flera nivåer (rot, delmål, del-delmål) radbryts inom raden; **…**-menyn och
      kryssrutan syns helt. Mål med föremålsikon och med torrhetsmätare (rad två) ser ut som förut.
- [ ] Den markerade raden efter **Show in tree** från Completed syns helt och listan scrollar dit.
- [ ] Dra och släpp en rad i Active fungerar som förut.
- [ ] **Ready**: titel, *in …* och saknade krav radbryts inom raden; progressbaren går ända till kanten.

**Vad som inte ska hända**
- Ingen horisontell rullningslist, ingen text som klipps mitt i ett ord vid kanten och ingen rad som blir
  oväntat hög.

---

## 23. Omstruktureringen (issue #27)

Koden är omskriven på många ställen men inget ska se ut eller fungera annorlunda. Jämför med 1.3.1 om något känns
fel. Använd en profil som redan har mål, så att det syns att sparade mål och inställningar är kvar.

**Start och sparat**
- [ ] Starta och logga in → alla mål, fästa mål, räknare och klara mål finns kvar, och inställningarna är oförändrade.
- [ ] Stäng av pluginet och slå på det igen → panelen kommer tillbaka och inga fel syns i loggen. Loggen ska inte ha
      någon rad med *Missing resource* eller *Could not read resource*.

**Ikoner** (väljs nu på ett ställe, och bossarnas kommer ur RuneLite)
- [ ] Mål av varje typ har rätt ikon i Active, Ready, Completed, på kartan och som fäst mål: skill, föremål, quest,
      diary, combat achievement, total level, combat level, quest points, poäng (t.ex. Slayer och en utan egen skill),
      collection log-föremål och collection log-antal.
- [ ] **Add goal › Kill count**: sök på några bossar, *clue* och *rifts* → bossarna har sina egna ikoner och alla
      clue-nivåer samma clue-ikon. En NPC har combat-ikonen och en egen räknare stats-ikonen.
- [ ] Ett manuellt mål utan krav har ingen ikon.

**Templates**
- [ ] Välj varje genererad template i tur och ordning: Quest cape, Achievement diary cape, Max cape, Base N, Skill
      ladder, Total level, Combat level, Combat Achievements tier, Quest series, All diaries in a tier, Diary reward
      items, Barrows set, Collection log page och Collection log slots. Namn, beskrivning, ikon, val och
      förhandsvisning stämmer.
- [ ] **Collection log page**: en sida med en boss (t.ex. Zulrah) och *Kill count goal* över 0 ger ett KC-mål. En sida
      med flera bossar (t.ex. Dagannoth Kings) och en utan räknare (t.ex. Slayer) ger inget. Föremål med känd drop
      rate får torrhetsmätare.
- [ ] Sök på taggar, t.ex. *grandmaster*, *ardy cloak* och *dharok* → rätt template visas medan du skriver.
- [ ] **Update from template** på ett mål som lades till i en tidigare version → inga oväntade ändringar föreslås.

**Dialoger**
- [ ] **Save as template**: spara ett mål, spara över det och spara som ny. Namn, beskrivning och taggar är förifyllda
      och sparas. Ett tomt namn ger ett felmeddelande, och det du skrivit finns kvar.
- [ ] Högerklicka på en egen template › **Edit name, description and tags...** → fälten är förifyllda och ändringen syns.
- [ ] **Share** och **Import...**: kopiera, spara som fil, läs in filen och klistra in en trasig sträng → samma texter
      och felmeddelanden som förut, och texten radbryts i dialogen.
- [ ] **Link to another goal**: listan filtreras medan du skriver, och OK utan val ger *Pick a goal in the list.*
- [ ] Redigera ett kill count-mål för en NPC → nuvarande antal fylls i när du skriver ett känt namn.
- [ ] Fäst fler mål än gränsen, och skriv bokstäver i **Set value** → meddelandena visas.

**Fönster**
- [ ] Flytta och ändra storlek på kartan, stäng den och starta om klienten → den öppnas där den var.
- [ ] Minimera kartan och välj **Show on map** på ett mål → fönstret tas fram och målet markeras.
- [ ] Klara ett mål med kartan öppen → noden pulserar. Klara ett med kartan stängd och öppna den → ingen puls.
- [ ] Stäng av pluginet med kartan öppen → den stängs, och platsen är sparad nästa gång.

**Vad som inte ska hända**
- Inga nya texter, färger eller storlekar, inga mål som försvinner eller bockas av av sig själva.

---

## 24. Texten i förloppsstaplarna (issue #28)

Ha gärna så många mål att listan får en rullningslist, eftersom raderna då är som smalast.

**Active**
- [ ] Ett föremålsmål med stora tal (t.ex. 77.4K av 100K) visar hela `77.4K/100K`, centrerat i stapeln.
- [ ] Fäst ett mål, t.ex. 235 av 500 → hela `235/500` syns bredvid pinnen.
- [ ] Ett collection log-mål som delmål, även två och tre nivåer ner → hela `Not logged` syns.
- [ ] Kill count-mål (`12,345 / 50,000 kc`), XP-mål med *gained*, diary (`3/10 tasks`) och räknarmål (`22/23`) syns helt.
- [ ] En egen räknare med **-** och **+** visar hela texten på rotnivå. Tryck på **+** → siffran och stapeln ändras direkt.
- [ ] Få XP eller föremål med panelen öppen → texten och stapeln uppdateras utan att raden blinkar.
- [ ] Hovra över en stapel → hover-texten visar siffrorna. Diary, quest och combat achievement har nu också sin status
      där. Högerklick på stapeln öppnar menyn som förut.

**Ready**
- [ ] Samma mål visar hela texten i sina staplar. Quests har fortfarande ingen stapel.

**Vad som inte ska hända**
- Inga rader bredare än panelen, ingen ny färg, höjd eller typsnitt på staplarna. Texten ligger ovanpå fyllnaden.
- En mycket lång text på en djupt indragen rad kan fortfarande kortas med "…"; då visar hover-texten allt.

---

## 25. Gem sack, tote, satchel och pouch (issue #29)

Det räcker att ha **en** av påsarna. Ha ett item-mål för en uncut gem som den rymmer (opal, jade eller red topaz för
pouch, satchel och tote) och håll musen över målet för att se antalet.

**Hitta Check-texten i loggen.** Starta dev-klienten från grenen (`.\gradlew.bat run`, startar med `--debug`), använd
**Check** en gång med gems i påsen och en gång när den är tom. Vänta några minuter eller stäng klienten, öppna
`%USERPROFILE%\.runelite\logs\client.log` och sök på `CheckedStorages`:
- `GEM_POUCH contains {…}` eller `GEM_SACK contains {…}` – svaret tolkades. Pouch, satchel och tote heter alla `GEM_POUCH`.
- `Unknown answer to Check on …: <text>` – texten kändes inte igen. Skicka hela raden.
- `Part of the answer to Check on …: <text>` följt av `No known answer to Check on …` – bara en del av svaret kom eller
  tolkades. Skicka raderna.
- `Could not read …: <text>` – svaret var motsägelsefullt eller fler än påsen rymmer. Skicka raden.

**Med bara en av påsarna**
- [ ] Logga in → innehållet räknas inte, och tipset *"Use Check on your gem …"* syns en gång. **Check** → antalet
      stämmer och tipset försvinner.
- [ ] Check på en tom påse → tipset försvinner och antalet är oförändrat.
- [ ] **Fill** → antalet är oförändrat. Ny Check → samma antal.
- [ ] **Empty** till inventory → antalet är oförändrat. Töm bara delvis (fullt inventory) → antalet kan bli för lågt
      tills nästa Check, aldrig för högt.
- [ ] Check, öppna banken och tryck på **Empty containers** → antalet är oförändrat.
- [ ] Öppen påse med känt innehåll: bryt vid gem rocks → antalet ökar med en per gem. Stäm av med Check.
- [ ] Stängd påse: bryt en gem → den räknas en gång, i inventory.

**Om du har gem bag och en mindre påse**
- [ ] Check på båda → båda räknas. Töm den mindre → gem bagens antal är oförändrat.
- [ ] Båda öppna: en opal räknas i den mindre påsen och en sapphire i gem bag, en gång var.

**Om du uppgraderar**
- [ ] Gör en gem sack → gem bagens gamla antal räknas inte längre. Check på säcken → rätt antal.

**Silklined herb sack** (om du har en)
- [ ] Check med örter i → de räknas. Check på en tom säck → tipset försvinner.

**Vad som inte ska hända**
- Ett antal som är högre än det du har. Gem bag, coal bag, herb sack, fish barrel och log basket fungerar som förut (§15, §19).

**Texter att bekräfta** (från andra plugins källkod och OSRS Wiki):

| När | Väntad text |
|---|---|
| Check, pouch/satchel/tote | `Opal: 1 / Jade: 2 / Red Topaz: 3` |
| Check, gem sack | samma rad, följd av gem bagens rader |
| Check, tom | `The gem bag is empty.` (även för de andra) |
| Gem rocks | `You just mined a piece of Jade!` / `You just mined an Opal!` |
| Check, silklined herb sack | `You look in your silklined herb sack and see:` |

---

## 26. Popup för ett helt huvudmål (issue #30)

**Snabbt sätt att få popupen**
1. Välj två billiga föremål som du **inte** har någonstans, t.ex. ett bucket och ett jug från en general store. Öppna
   banken en gång efter inloggning och vänta minst tio sekunder.
2. **Add goal...** → skapa målet *Popup test* utan krav och kryssa i **Show as counter**. Utan krysset bockas det aldrig
   av automatiskt.
3. **⋮ › Add sub-goal** två gånger: ett **Item**-mål för varje föremål, antal 1.
4. Skaffa det första föremålet → delmålspopupen. Skaffa det andra → huvudmålets popup.
5. **Igen:** släpp båda föremålen på marken och bocka av delmålen med **Mark as not done** (huvudmålet öppnas då också).
   Plocka upp dem ett i taget.

**Popupen**
- [ ] Första föremålet: samma popup som förut, *Goal completed!* och *1/2 sub-goals done in Popup test*, med **Sub-goal
      sound** direkt.
- [ ] Andra föremålet: **en enda** popup, *Main goal completed!*, *Popup test* och *2/2 sub-goals done*. Den är större, har
      dubbel guldram och visas tre sekunder längre än **Popup duration**.
- [ ] **Main goal sound** spelas ungefär en sekund efter att popupen dyker upp. **Sub-goal sound** spelas inte.
- [ ] Håll musen över popupen direkt när den kommer → den stannar, och ljudet spelas ändå, en gång.
- [ ] Ett rotmål **utan** delmål → den vanliga lilla popupen, men med **Main goal sound** efter en sekund.
- [ ] Klara två delmål i olika mål och ett huvudmål nästan samtidigt (plocka upp fort) → den som visas får visas klart,
      sedan kommer huvudmålet före övriga delmål.
- [ ] **Popup: Only main goals** → bara huvudmålets popup. **Play sound** av → popup utan ljud.
- [ ] **Helst också:** ett riktigt sista föremål på en collection log-sida, eftersom spelets eget ljud spelas då.

**Om ljudet inte hörs:** vänta några minuter eller stäng klienten, öppna `%USERPROFILE%\.runelite\logs\client.log` och sök på
`Queued popup` och `Played sound`:
- `sound: -1` – **Play sound** var av. `sound: 2930` är Fanfare, `sound: 4218` är Trophy ding.
- `Played sound 2930 … (sound effect volume: 0)` – ljudeffekter är avstängda i spelet.
- `Played sound 2930 …` med volym över 0 – pluginet spelade ljudet. Skriv vad du hörde, och vad spelet själv spelade.
- `Queued popup` utan `Played sound` – ett fel i pluginet. Skicka raderna.

**Vad som inte ska hända**
- Två popuper för samma sista delmål, ett blinkande fönster, eller en ändrad delmålspopup.

---

## 27. Slutdatum (issue #32)

Gör gärna en säkerhetskopia först: **...** › **Export all goals...**. En äldre version av pluginet kan inte ändra målen
efter att den nya har sparat dem.

**Innan något mål har ett datum**
- [ ] Active, Ready och kartan ser ut som förut: inga rubriker i Active och ingen datumlista på kartan.

**Sätta datum**
- [ ] **Add goal...** → **Deadline (optional)** är tomt. Skriv `2026-12-31` → raden under visar datumet och dagar kvar.
- [ ] Skriv `31/12/2026` → röd text. **OK** ger ett felmeddelande, inget sparas och det du skrivit finns kvar.
- [ ] **Pick...** → This week (söndag), This month, This year och datum du redan använder, varje datum en gång. **Clear**
      tömmer fältet.
- [ ] Ett datum som har passerat påpekas i rött men går att spara.
- [ ] Ett delmål med senare datum än målet ovanför → *Later than …*, men det går att spara.
- [ ] Ett quest-mål med **Add the quest's requirements as sub-goals** och ett datum → bara questet får datumet.
- [ ] **Add from template...** med ett datum → templatens huvudmål får det. Lägg till en template vars huvudmål du redan har
      med datum → en upplysning, och målet behåller sitt datum.
- [ ] Högerklicka › **Set deadline...** i Active, Ready och på kartan: sätt, ändra och ta bort (töm fältet).
- [ ] Redigera bara titeln på ett mål med datum → datumet finns kvar. Quick add ger mål utan datum.

**Active**
- [ ] Grupperna kommer i ordningen Overdue, närmaste datum först, No deadline, Completed. Rubriken visar datum, dagar kvar och
      antal, och fälls ihop med ett klick.
- [ ] Orange från tre dagar före till och med dagen, rött när datumet passerat.
- [ ] Ett delmåls datum står på dess rad och flyttar inte huvudmålet.
- [ ] Dra ett huvudmål inom gruppen → det flyttas. Dra det till en annan grupp → ingen linje, och inget händer.
- [ ] **Move up** och **Move down** stannar i gruppen. Ta bort alla datum → målens ordning är som du lämnade den.
- [ ] **Hide completed** döljer Completed. **Collapse all** fäller ihop målen men inte grupperna.
- [ ] Fäll ihop en grupp och välj **Show in tree** på ett av dess mål i Ready → gruppen öppnas.
- [ ] Långa titlar, datum och staplar ryms i panelen, även med rullningslist.
- [ ] **Om det går:** ha klienten igång över midnatt → dagar kvar och grupper uppdateras inom en minut.

**Ready och Next goals**
- [ ] Mål med närmast datum ligger först i varje grupp i Ready, och först i overlayn.
- [ ] Ett delmål utan eget datum under ett mål med datum räknas som lika brådskande.

**Kartan**
- [ ] Välj ett datum bredvid **Show** → bara huvudmål med datumet, eller med ett delmål som har det, visas med allt under sig.
      **Show** listar samma mål.
- [ ] **Hide completed** → datum som bara klara mål har försvinner ur listan.
- [ ] Sök på, eller välj **Show on map** för, ett mål som filtret döljer → filtret stängs av och målet visas.
- [ ] Datumet står i detaljerna till höger.

**Vad som inte ska hända**
- Popupar, ljud eller chattmeddelanden om datum, eller datum i en exporterad sträng.

---

## 28. Färger och procent i förloppsstaplarna (issue #33)

**Förberedelse:** skapa **Skill**-mål på olika avstånd från dina nivåer, så att du får staplar under 50 %, runt 60 %,
runt 75 % och över 90 %. Procenten på raden visar var de hamnar.

- [ ] Upp till 50 % är stapeln orange. Sedan går den mot gult (75 %) och dämpat grönt (nära 100 %).
- [ ] Klargrönt syns aldrig på ett mål som inte är klart. Ett räknarmål på t.ex. 9/12 är gult, inte grönt.
- [ ] Nivåmål visar procent, t.ex. `83/90 (50%)`, och den stämmer med stapelns längd. Total XP, föremål, KC, quests och
      diaries ser ut som förut.
- [ ] Texten går att läsa på alla färger, även där stapeln slutar mitt i texten.
- [ ] Ett nivåmål på femte delmålsnivån eller djupare visar bara `83/90`. Hover-texten säger `Level 83 / 90 (50%)`.
- [ ] Samma mål har samma färg i **Active**, **Ready**, på **kartan**, som **fäst mål** (panel och infobox) och i
      **Next goals**.
- [ ] Fäst mål och Next goals: byt titel på målet till något långt → procenten försvinner, `83/90` är kvar. En infobox
      visar bara `50%`.
- [ ] Träna med kartan öppen → procenten och färgen ändras utan att du klickar på kartan.
- [ ] Fäst ett mål, stäng av **Unpin completed goals** och klara det → *Done* i infoboxen och stapeln i panelen är
      klargröna.

---

## 29. Empty containers i en deposit box (issue #34)

**Förberedelse:** ha ett item-mål för något som ligger i en förvaring med Check, t.ex. en gem sack. Öppna banken en gång
och se till att minst **en** av samma sort ligger där. Använd **Check**.

- [ ] Öppna en deposit box och klicka på **Empty containers** → antalet är oförändrat hela tiden.
- [ ] Öppna banken → fortfarande samma antal, inget räknas dubbelt.
- [ ] Upprepa med varje förvaring du har i inventory, och med flera samtidigt.
- [ ] Använd **Check** efter tömningen, innan banken öppnas → förvaringen är tom och antalet är oförändrat.
- [ ] Dubbelklicka på **Empty containers** → oförändrat antal.
- [ ] **Bär** en log basket eller fish sack barrel i utrustningen → antalet sjunker tills banken öppnas. Det är avsiktligt.
      Notera om den tömdes: då kan även burna förvaringar räknas direkt.
- [ ] Lämna in samma sort från inventory och klicka på **Empty containers** direkt efter → oförändrat antal.
- [ ] Ha okänt innehåll (logga in utan Check) → **Empty containers** ändrar inte antalet förrän banken öppnas.
- [ ] En sort som **inte** finns i banken → antalet sjunker, och är rätt när banken öppnats. Det är avsiktligt.
- [ ] **Plank sack** med plankor → **Empty containers** ger oförändrat antal, även efter att banken öppnats.
- [ ] **Empty containers** i den vanliga banken → oförändrat antal, som förut.

**Full bank** (går att prova med bank fillers): töm en sort som inte finns i banken. Skriv av **alla** chattrader exakt, och
notera vad som blev kvar i förvaringen. Antalet får aldrig bli högre än det du faktiskt har.

---

## Feedback

Skriv en issue med rätt mall:
[Bugg](https://github.com/Sebsson/gielinor-goals/issues/new?template=1-bugg.yml) ·
[Friktion](https://github.com/Sebsson/gielinor-goals/issues/new?template=2-friktion.yml) ·
[Idé](https://github.com/Sebsson/gielinor-goals/issues/new?template=3-ide.yml) ·
[Template-önskemål](https://github.com/Sebsson/gielinor-goals/issues/new?template=4-template.yml) ·
[Datafel](https://github.com/Sebsson/gielinor-goals/issues/new?template=5-datafel.yml)

Snabbanteckning under testet (för över till issues efteråt):

```
Typ: Bugg / Friktion / Idé
Område: (t.ex. Karta)
Vad hände / vad var krångligt / idén:
Förväntat / förslag:
Steg:
Kontotyp och version:
```
