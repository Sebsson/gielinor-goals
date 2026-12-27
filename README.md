# Gielinor Goals

Plan your Old School RuneScape account in the RuneLite sidebar. Goals tick themselves off from game data, templates
lay out long grinds for you, and a goal map shows how everything connects. Made with ironmen in mind, useful for any
account.

![The Gielinor Goals panel with goals, sub-goals and progress bars](docs/images/panel.png)

## Features

- **Goals of every kind, ticked off automatically**
  - Skills: a level (virtual levels up to 126), an amount of XP, or XP gained from now
  - Items, counting your inventory, equipment, bank, seed vault, rune pouch, plank sack and, while you are aboard, your
    boat's cargo hold, optionally with variants such as charged and uncharged versions
  - Items in your fish barrel, log basket, coal bag, herb sack and gem containers (gem bag, pouch, satchel, tote and
    sack), after you use **Check** on them
  - Quests, achievement diaries (with progress such as `7/11 tasks`) and combat achievement tasks
  - Collection log: an item being in your log, even if you no longer own it, or a number of log slots
  - Total level, combat level and quest points
  - Kill counts: bosses, clues and minigames from the game's own chat messages and the official hiscores, other NPCs
    counted from their loot, and manual counters you count yourself
  - Manual goals for anything else
- **Goals inside goals.** Nest goals as deep as you like. A goal can sit under several parents, for example a quest
  needed for both Barrows gloves and the Quest cape, and is stored once. Show a goal as a counter (`142/170`) to see
  how many of its sub-goals are done.
- **Templates.** Add a whole plan in one go:
  - Quest cape, Achievement diary cape and Base N (every skill to a level you choose)
  - Ironman templates: Barrows gloves, Bow of Faerdhinen with crystal armour, Dragon warhammer, Doom of Mokhaiotl,
    The Hueycoatl, Fire cape, Infernal cape, Dragon defender, Fighter torso, Ava's assembler, Graceful, Rune pouch,
    Imbued god cape, Zenyte jewellery, and Ardougne cloak with fairy rings
  - Collection log: every item on a page you choose, with an optional kill count goal where the page has one boss, or a number of
    log slots
  - Optional full quest chains: every prerequisite quest, skill level and quest point requirement is added too
  - Goals you already have are linked in instead of copied, and parts you have already done are ticked off quietly
  - Search by name or nickname (`bowfa`, `dwh`, `huey`, `torso` …), grouped by early, mid and late game
  - **Update from template** offers what a newer version of a template adds
- **Dry-streak meter.** Item goals can have a drop source, and collection log pages bring known ones along. While you hunt, the goal shows your kill count against the
  drop rate (`1,240 kc · 1.6× rate`) and the chance you would have had it by now. When it drops, the kill count is
  saved.
- **Deadlines.** Give any goal an optional date. The Active tab then groups your goals by date with overdue ones first,
  the Ready tab and the overlay put the most urgent goals first, and the map can show just the goals for one date.
- **Completion popup and sound.** A popup and an optional game sound tell you when a goal is done, with a separate
  sound for main goals.
- **Completed tab.** Everything you have finished, grouped by date, with how long each goal took.
- **Ready tab.** Everything you can do right now in one list, grouped by type. Quests are checked against their skill,
  quest point and earlier quest requirements; the ones you can't do yet are listed last with what they need.
- **Goal map.** A separate window that draws your goals as a graph: shared goals once with several arrows, collapsible
  groups, pan and zoom, search, and highlighting of everything a goal needs and unlocks. Click a goal for its
  details, double-click to edit, right-click for the same menu as in the panel.
- **Next goals overlay.** An optional overlay shows your next few goals and how close you are. It only suggests goals from the
  Ready tab.
- **Pinned goals.** Right-click a goal and choose **Pin to screen** to keep up to five goals in the game view, with
  their progress, in a movable panel or as infoboxes.
- **Open on wiki.** Most goals link to their OSRS Wiki page.
- **One list per account.** Every RuneScape account and game mode has its own goals, stored in your RuneLite profile.

![The template dialog with the Bow of Faerdhinen template and its full quest chain](docs/images/template-dialog.png)

![The goal map with the Infernal cape and The Hueycoatl](docs/images/goal-map.png)

![A completion popup in game, with a pinned goal in the top left corner](docs/images/completion-popup.png)

## Getting started

1. Open the **Gielinor Goals** panel from the sidebar and log in.
2. Click **Add from template...** and pick a plan, for example *Barrows gloves* or *Quest cape*, or click
   **Add goal...** for a single goal. Type in the field below to add a quick manual goal.
3. Open your bank once so banked items are counted. The bank is remembered between sessions.
   Use **Check** on your fish barrel, log basket, coal bag, herb sack or gem container to count what is in it. Do this
   again after you log in or gather with it open. Items you move in yourself with Fill or Use are counted right away.
4. Right-click a goal (or click `...`) to add sub-goals, edit, set a deadline, link it under another goal or show it on the map.
5. Click **Map** at the top of the panel to see how your goals connect.

For diary goals, open that diary's journal in game and each task is added as a sub-goal.

### Settings

| Setting | Default | Description |
|---|---|---|
| Hide completed goals | Off | Hide goals that are ticked off, including their sub-goals |
| Chat message on completion | On | Show a chat message when a goal is ticked off automatically |
| Show next goals overlay | On | Show your next goals in the game view |
| Goals in overlay | 3 | How many upcoming goals the overlay shows (1–10) |
| Popup | All goals | Which automatically completed goals show a popup: all, only main goals, or none |
| Popup duration | 4 s | How long each popup stays on screen (2–10 s). Main goals with sub-goals stay 3 s longer |
| Play sound | On | Play a game sound with each popup, at the in-game sound effect volume |
| Sub-goal sound / Main goal sound | Trophy ding / Fanfare | The sounds for sub-goals and top-level goals |
| Show time to complete | On | Show how many days each goal took, when both dates are known |
| Fetch from hiscores | On | Look up kill counts, clues and activities on the official OSRS hiscores |
| Show pinned goals as | Overlay panel | Pinned goals in an overlay panel with progress bars, or one info box per goal |
| Unpin completed goals | On | Unpin a goal after it is completed. When off, it stays pinned and dimmed |

## How it works

Almost all data comes from the game client itself. The only network request is the kill count lookup on the official
OSRS hiscores, made through RuneLite's own hiscore client straight to Jagex's servers. It runs after login and when
you add a kill count goal, and can be turned off with *Fetch from hiscores*.

- Skills and items come from RuneLite events. The bank and seed vault can only be read while they are open, so their
  contents are cached per account. Items you deposit through a deposit box are added to that cache. The rune pouch
  and plank sack are read from their game variables, and your boat's cargo hold counts only while you are aboard.
- Quests, diaries and combat achievements are read from game variables. The list of combat achievement tasks is read
  from the game cache, so it stays up to date with the game.
- The collection log is read when you open it yourself; the plugin never clicks anything for you. Open the item's page,
  or click *Search* in the log to have all of it read at once. New items are picked up while you play. Another
  player's log is ignored.
- Kill counts come from the game's chat messages, the hiscores and NPC loot. The chat message always wins; the
  hiscores lag behind and are only used when they are higher.
- Diary tasks are read from the journal text when you open it, because the task texts are not part of the game cache.

## Data sources

Template contents and quest requirements were compiled by hand from the
[Old School RuneScape Wiki](https://oldschool.runescape.wiki): requirements, item amounts, drop rates and quest
prerequisites. Each template file names the wiki pages it is based on and the date they were read. The plugin ships
this data as static files (`quest-requirements.json` and the template files) and downloads nothing while it runs.

The OSRS Wiki's content is available under the
[Creative Commons Attribution-NonCommercial-ShareAlike 3.0](https://creativecommons.org/licenses/by-nc-sa/3.0/)
license. Item, NPC and quest names are those of the game, © Jagex.

## Known limitations

- Items sent to the bank in other ways than a deposit box (an imp-in-a-box, a looting bag, collecting from the Grand
  Exchange to the bank) are counted the next time you open your bank.
- The contents of a fish barrel, log basket, coal bag, herb sack or gem container are only known when you use Check, and are
  forgotten when you empty it, die, log out or put it away. If in doubt they are not counted, so the number can be too
  low until you use Check again.
- Your boat's cargo hold may only be counted once you have opened it since logging in.
- Diary task sub-goals update when you open the journal, while the diary progress counter updates right away.
- Collection log goals are unknown until you have opened the item's page, or used *Search* in the log, once.
- NPC kill counts go up when an NPC drops loot, so kills of NPCs that sometimes drop nothing are not all counted.
- The quest requirement data does not cover every quest yet; quests without data are added without their chain
  and marked "Requirements not checked" in the Ready tab.
- The Ready tab checks skills, quest points and quests. Items, combat level and other special requirements are not
  checked, and skill levels that can be boosted count as missing until you have the real level
  or tick off the level goal yourself.

## Development

Requires a JDK (11 or newer).

```
./gradlew run
```

This starts a RuneLite development client with the plugin enabled. See
[Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts) to log in.

Run the unit tests with:

```
./gradlew test
```

## License

BSD 2-Clause, see [LICENSE](LICENSE).
