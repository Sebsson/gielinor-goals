# Changelog

Format: en sektion per release, nyast överst. Rubrikerna Nytt / Ändrat / Fixat. Versionen följer
PROCESS.md. Det som hamnar här visas också för användaren i en eventuell "Nyheter"-ruta, så skriv
för spelare.

## [Ej släppt]

## 1.4.0 – 2026-12-27

### Nytt
- **Mål kan ha ett slutdatum.** Sätt det när du lägger till eller redigerar ett mål, eller med **Set deadline...** i
  högerklicksmenyn. Active grupperas då efter datum med försenade mål överst, Ready och Next goals visar det mest
  brådskande först, och kartan kan visa bara målen för ett visst datum. Använder du inga datum ser allt ut som förut.
- **Gem sack, gem tote, gem satchel och gem pouch räknas.** Använd **Check** på dem, precis som på gem bag. En öppen
  påse räknar sedan de gems du bryter. Gem bag och en mindre påse räknas var för sig när du bär båda.
- **Ett helt huvudmål firas tydligare.** Popupen är större, har dubbel guldram, rubriken *Main goal completed!* och
  antalet klara delmål, t.ex. *23/23 sub-goals done*. Den visas tre sekunder längre och före väntande delmål. Ljudet
  spelas en sekund senare, så att det inte krockar med spelets eget.

### Ändrat
- **Förloppsstaplarnas färg visar hur nära ett mål är**: orange upp till halvvägs, sedan mot gult och dämpat grönt.
  Klargrönt betyder alltid att målet är klart. Det gäller i sidopanelen, på kartan, för fästa mål och i Next goals.
- **Nivåmål visar hur stor del av XP:n du har**, t.ex. `83/90 (50%)`, eftersom stapelns längd visar XP och inte nivåer.
  Där det är för trångt visas bara `83/90`. I sidopanelen står procenten då i hover-texten.

### Borttaget
- **Adventure journal är borttagen**, tillsammans med knappen **Journal** i Completed-fliken. Den användes lite och tog
  plats som behövs till annat. Dina mål och deras datum påverkas inte. Det dagboken redan har sparat ligger kvar,
  om den skulle komma tillbaka, men inget nytt samlas in.

### Fixat
- **Empty containers i en deposit box sänker inte längre antalet** för förvaringar i inventory, om sorten redan har en plats
  i din bank, och inte heller för plankor i en plank sack. Helt nya sorter och förvaringar som du bär i utrustningen
  räknas när du öppnar banken.
- **Texten i förloppsstaplarna syns i sin helhet i sidopanelen**, t.ex. `77.4K/100K` och `Not logged`, även på rader
  med pinne och på delmål. Ryms en mycket lång text ändå inte visas den när du håller musen över raden.
  Hover-texten i Active visar därför nu också status för diaries, quests och combat achievements.
- Ett räknarmål som blev klart för att dess delmål bara lästes in ger ingen popup, även om ett annat mål klaras samtidigt.

## 1.3.2 – 2026-12-22

### Ändrat
- Koden är omstrukturerad och mindre, så att den ryms inom Plugin Hubs gräns. Inget ska se ut eller fungera annorlunda.

### Fixat
- **Hide completed på kartan döljer också klara mål på toppnivå**, både på kartan och i listan **Show**. Ett klart mål
  som har något oklart under sig visas fortfarande. Blir det valda målet klart byter kartan till nästa, och är allt klart
  står det *All goals completed*.
- **Rader i sidopanelen blir aldrig bredare än panelen.** Titlar radbryts nu efter panelens bredd i alla flikar.
  Datumraden i fliken Completed kortas med "…" när den inte får plats, och hela texten visas när du håller
  musen över den.

## 1.3.1 – 2026-12-21

### Fixat
- **Forestry basket räknas.** Den saknar **Check**, så töm den en gång med **View › Empty basket**. Sedan räknas
  det den samlar, och **Fill** (direkt, via dialogen eller **Fill › Log basket**) flyttar stockar till korgen utan
  att antalet ändras. Tipset i hover-texten säger detsamma när du bär korgen.
- Efter **Empty containers** i banken räknas förvaringar du bär som tomma, så det du samlar därefter räknas direkt.

## 1.3.0 – 2026-12-21

### Nytt
- **Adventure journal: en dagbok över ditt konto.** Knappen **Journal** i Completed-fliken öppnar ett fönster som berättar
  dag för dag vad du gjort: klara mål, quests, diaries, combat achievement-nivåer, skillnivåerna 50, 60, 70, 80, 90 och 99 och
  nya föremål i collection loggen, även sådant du inte har mål för. Milstolpar samlas från och med nu. Det du gör på
  mobilen kommer med nästa gång du loggar in, utan exakt dag.

### Ändrat
- Kill count-mål som klaras av ett värde från hiscores får ungefärligt datum (≈), eftersom hiscores inte säger när
  antalet nåddes.

### Fixat
- **Förvaringar tappar inte längre räkningen när du samlar.** Stockar, fisk, kol, gems och örter som hamnar i
  inventory efter en **Check** räknas direkt, och det som ligger i log basket, fish barrel, coal bag, gem bag
  eller herb sack räknas fortfarande.
- **Öppna förvaringar räknas medan de samlar.** En öppen log basket, forestry basket, fish barrel, coal bag
  eller gem bag lägger till det den samlar, så länge du har använt **Check** på den. Herb sack räknas bara
  efter **Check**.
- Tipset om **Check** syns bara när innehållet inte är känt, och en tom förvaring räknas som kontrollerad.

## 1.2.0 – 2026-12-21

### Nytt
- **Lastrummet på din båt räknas** för föremålsmål medan du är ombord. Öppna lastrummet en gång efter
  inloggningen om innehållet inte syns.
- **Plank sack räknas** för föremålsmål.
- **Fish barrel, log basket, coal bag, gem bag och herb sack räknas** när du använder **Check** på dem. Gör
  om det efter inloggning och när något samlats direkt i en öppen förvaring. Det du själv lägger i med
  **Fill** eller **Use** räknas direkt. Innehållet slutar räknas när du tömmer förvaringen.
- **Mål för collection loggen.** Välj **Collection log item** för ett föremål som ska finnas i loggen, även
  om du inte har det kvar, eller **Collection log slots** för ett visst antal. Öppna sidan i loggen, eller
  klicka på **Search** i loggen för att läsa allt på en gång. Sedan bockas målen av medan du spelar.
- **Templates för collection loggen.** **Collection log page** lägger till alla föremål på en sida du väljer,
  t.ex. Zulrah, med ett valfritt kill count-mål för sidor som hör till en boss och torrhetsmätare där drop raten är känd.
  **Collection log slots** är ett mål för totalt antal. Lägger spelet till föremål på sidan får du med dem via
  **Update from template...**.
- **Fliken Ready: vad kan jag göra nu?** En lista över alla mål du kan göra direkt, grupperade efter typ
  och med det större mål de hör till. Quests kontrolleras mot krav på skills, quest points och tidigare
  quests. De som saknar något ligger längst ner med vad som behövs, t.ex. "Needs 70 Agility".
  Dubbelklicka på en rad för att hoppa till målet i Active.

### Ändrat
- Föremålsbilder i panelen laddas några åt gången, så att stora mål inte hackar.
- Next goals-overlayn och kartans markering följer samma regel och föreslår inte längre quests du saknar
  krav för. Är allt blockerat visar overlayn vad det första questet behöver.
- Ett räknarmål med eget krav (t.ex. en diary) föreslås när alla dess delmål är klara.

### Fixat
- Föremål som du lämnar in i en **deposit box** räknas direkt, så att framsteget inte längre sjunker
  tills du öppnar banken.
- Med **Hide completed** på hoppar panelen nu till en nyss tillagd template i stället för att visa en
  ruta om dolda mål.

## 1.1.0 – 2026-12-16

### Nytt
- **Fäst mål på skärmen.** Högerklicka på ett mål i panelen eller på kartan → **Pin to screen**.
  Upp till fem mål visas med siffror och progressbar (t.ex. blood runes "1,240 / 5,000") i en flyttbar
  panel eller som infoboxar, och uppdateras direkt när du craftar eller får XP. Fästningen sparas per
  konto. Klara mål pulsar och lossas (går att stänga av).

### Ändrat
- Skärmbilder i README och versionsnummer på Plugin Hub-sidan.
- Processdokumentation i `docs/`.

### Fixat
- Mål som klarades strax efter en laddningsskärm (teleport, dungeon, regiongräns) blev tyst ≈-klara
  utan popup.
- Ett räknarmål öppnas nu igen när man tar bort bocken på ett delmål.

## 1.0.0 – 2026-11-24 (första versionen på Plugin Hub, i efterhand)

Historiken i korthet:

- **Mål och krav:** mål med delmål som bockas av automatiskt för skills (nivå och XP-vinst),
  föremål (inventory, equipment, bank, seed vault, rune pouch), quests, diaries, combat
  achievements, total level, combat level, quest points, kill count och poäng.
- **Popup och ljud** när mål klaras, med popup-nivå och val av ljud.
- **Completed-flik** med historik, datum och "tog X dagar".
- **Delade mål** under flera föräldrar och aggregerade mål ("X av Y").
- **Kill count** från chatt, loot och hiscores, med torrhetsmätare för drops.
- **Templates:** quest cape, diary cape, max cape, skills, CA:s, quest-serier, ironman-paket,
  unlocks, utrustning, outfits, capes och raids; uppdatering från template; egna templates.
- **Export och import** via delningssträngar eller fil.
- **Målkarta** i ett eget fönster.
- **Dra och släpp** för att ändra prioritet.
