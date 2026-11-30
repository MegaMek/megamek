# MegaMek scenario files (V2): every key

This page is written from the loader's own list of keys (`ScenarioKeys`). Do not edit it by hand.

A key not on this page is ignored by MegaMek. The log and the Scenario Editor name such keys.

Upper and lower case matter. "Written by" says which MegaMek tool sets the key; a dash means only a text editor can.

## Keys of the top level of the file

| Key | What it does | Written by |
|---|---|---|
| `MMSVersion` | Must be 2; marks the file as a V2 scenario. | Scenario Editor, lobby save |
| `name` | The scenario's name, as the scenario list shows it. | Scenario Editor, lobby save |
| `description` | The briefing shown when the scenario is chosen. | Scenario Editor, lobby save |
| `planet` | Where the fight happens; shown with the briefing. | Scenario Editor |
| `gametype` | TW (the default), AS for Alpha Strike or SBF for Strategic BattleForce. | - |
| `singleplayer` | true: the first faction is the player and bots run the rest. false: the game opens the lobby. | Scenario Editor, lobby save |
| `map` | The board: a board file name, or a block of the map keys. | Scenario Editor, lobby save |
| `maps` | Several boards at once, each a block of the map keys. | - |
| `options` | The game options; see the options keys. | Lobby save |
| `FixedGameOptions` | false lets the player change the game options before play. | - |
| `planetaryconditions` | Weather, light and the rest; see the planetary conditions keys. | Lobby save |
| `fixedplanetaryconditions` | false lets the player change the planetary conditions before play. | - |
| `factions` | The sides; a list of faction blocks. | Scenario Editor, lobby save |
| `messages` | Messages shown to the player when their trigger fires. | - |
| `end` | Triggers that end the game. | - |
| `victory` | Victory conditions that apply to every faction. | - |
| `victoryLevels` | Names for ranges of victory points, such as a marginal victory. | - |
| `events` | Things that happen when a trigger fires, such as new bot settings. | - |
| `scanTargets` | The ids of units that count as scan targets. | - |
| `c3` | C3 networks: a list of networks, each naming unit ids. | Lobby save |
| `transports` | Units that start carried: carrier id, then the ids it carries. | Lobby save |
| `ExternalId` | An id another program uses to find the game again. | - |

## Keys of a faction

| Key | What it does | Written by |
|---|---|---|
| `name` | The faction's name; it becomes the player name. | Scenario Editor, lobby save |
| `team` | Factions with the same team number are allies. | Scenario Editor, lobby save |
| `deploy` | Where the faction deploys: an edge name, or a block of the deploy keys. | Scenario Editor, lobby save |
| `camo` | The faction's camo: an image beside the scenario or a path in the camo folder. | Lobby save |
| `bot` | How a bot plays this faction; see the bot keys. | Lobby save |
| `units` | The faction's units; a list of unit blocks. | Scenario Editor, lobby save |
| `objectives` | Objective flags this faction owns; a list of objective blocks. | Scenario Editor |
| `objects` | Carryable objects placed for this faction. | - |
| `victory` | Victory conditions for this faction. | - |
| `fleefrom` | The area of the board this faction's units flee from. | - |
| `startingVictoryPoints` | Victory points the faction starts with. | - |
| `minefields` | Minefields the faction places before play. | - |

## Keys of a faction's deploy block

| Key | What it does | Written by |
|---|---|---|
| `edge` | The board edge the faction deploys from, such as N or SW. | Scenario Editor, lobby save |
| `offset` | How many hexes in from the edge the deployment zone starts. | Lobby save |
| `width` | How many hexes deep the deployment zone is. | Lobby save |
| `area` | A deployment area drawn with the hex area keys, in place of an edge. | Lobby save |

## Keys of a faction's bot block

| Key | What it does | Written by |
|---|---|---|
| `ai` | Which bot plays the faction: princess or caspar. | Lobby save |
| `selfpreservation` | 0 to 10: how much the bot protects its own units. | Lobby save |
| `fallshame` | 0 to 10: how much the bot avoids moves that may make it fall. | Lobby save |
| `hyperaggression` | 0 to 10: how hard the bot presses toward the enemy. | Lobby save |
| `mutualsupport` | 0 to 10: how closely the bot's units stay together. | Lobby save |
| `herdmentality` | The old name of mutualsupport; still read. | - |
| `bravery` | 0 to 10: how much damage the bot accepts to deal damage. | Lobby save |
| `posture` | attack, defend or auto. | Lobby save |
| `forcedwithdraw` | true: crippled units withdraw. | Lobby save |
| `withdrawto` | The edge crippled units withdraw to. | Lobby save |
| `flee` | true: the whole force leaves the board. | Lobby save |
| `fleeto` | The edge the force leaves by. | Lobby save |
| `prioritytargets` | Units the bot goes for first, by unit id. | - |
| `description` | A name for this set of bot settings. | - |

## Keys of a unit

| Key | What it does | Written by |
|---|---|---|
| `fullname` | Which unit this is: chassis and model, as the unit list names it. | Scenario Editor, lobby save |
| `type` | The kind of unit block, for Alpha Strike and Strategic BattleForce units. | - |
| `include` | A file beside the scenario that holds more unit blocks. | - |
| `id` | The unit's number in this scenario; other keys name units by it. | Scenario Editor, lobby save |
| `at` | The hex the unit starts on, as [column, row] counted from 1. | Scenario Editor |
| `x` | The start column, counted from 1; used with y in place of at. | - |
| `y` | The start row, counted from 1; used with x in place of at. | - |
| `board` | The id of the board the unit starts on, when there are several. | - |
| `facing` | 0 (north) to 5, clockwise. | Scenario Editor |
| `deploymentround` | The round the unit enters; 0 or missing means from the start. | Scenario Editor, lobby save |
| `offboard` | The unit starts off the board in this direction: NORTH, SOUTH, EAST or WEST. | Lobby save |
| `distance` | How many hexes off the board an off-board unit is. | Lobby save |
| `elevation` | The unit's starting elevation, for VTOLs and the like. | Lobby save |
| `altitude` | 0 (landed) to 10, for aerospace units. | Lobby save |
| `velocity` | The starting velocity of an aerospace unit. | Lobby save |
| `status` | States the unit starts in: prone, hidden, shutdown, hulldown. | Scenario Editor, lobby save |
| `force` | The force the unit belongs to, as a force string. | Lobby save |
| `commander` | true: the unit is its force's commander. | Lobby save |
| `autoeject` | false switches automatic ejection off. | Lobby save |
| `crew` | The pilot or crew; see the crew keys. | Lobby save |
| `camo` | The unit's own camo, as a path in the camo folder; without it the unit uses its faction's. | Lobby save |
| `unitfile` | A unit file kept with the scenario, for a design that is not in the unit list. | Lobby save |
| `quirks` | The unit's quirks, by their option names; quirks left out are switched off. | Lobby save |
| `damage` | A starting damage level: none, light, moderate, heavy or random. | Scenario Editor |
| `damagepoints` | Random starting damage, as a number of 5-point hits. | - |
| `remaining` | Armor and structure left, by location; see the remaining keys. | Lobby save |
| `crits` | Critical slots that start hit, by location. | Lobby save |
| `ammo` | Shots left in ammo bins, by location and slot. | Lobby save |
| `bombs` | The bomb load of a fighter. | Lobby save |
| `fleefrom` | The area of the board this unit flees from. | - |

## Keys of a unit's at block

| Key | What it does | Written by |
|---|---|---|
| `x` | The start column, counted from 1. | - |
| `y` | The start row, counted from 1. | - |
| `board` | The id of the board the unit starts on. | - |

## Keys of a unit's crew block

| Key | What it does | Written by |
|---|---|---|
| `name` | The pilot's name. | Lobby save |
| `callsign` | The pilot's callsign. | Lobby save |
| `gunnery` | The gunnery skill, 0 to 8. | Lobby save |
| `piloting` | The piloting skill, 0 to 8. | Lobby save |
| `hits` | Hits the pilot has already taken, 0 to 6. | Lobby save |
| `portrait` | The pilot's portrait, as a path in the portraits folder. | Lobby save |
| `edge` | Edge points; used only when the Edge game option is on. | Lobby save |
| `abilities` | Special pilot abilities, by their option names. | Lobby save |
| `others` | The crew members after the first, in seat order, each with the crew keys. | Lobby save |
| `skill` | A single skill value, for Alpha Strike and Strategic BattleForce units. | - |

## Keys of a unit's remaining block

| Key | What it does | Written by |
|---|---|---|
| `armor` | Armor points left, by location abbreviation; add R for rear armor. | Lobby save |
| `internal` | Internal structure left, by location abbreviation. | Lobby save |

## Keys of the map, or a board in it

| Key | What it does | Written by |
|---|---|---|
| `file` | A board file, looked for beside the scenario first and then in the boards folder. | Scenario Editor, lobby save |
| `boards` | Several boards joined into one map, row by row. | - |
| `cols` | How many boards wide a joined map is. | - |
| `modify` | Changes to a board: rotate, fliph or flipv. | - |
| `surprise` | A list of boards; one is picked at random. | - |
| `random` | Folders of boards; one board is picked at random. | - |
| `bridgecf` | The construction factor every bridge on the board gets. | - |
| `type` | A map with no board file: sky, lowaltitude, atmospheric, space or highaltitude. | Lobby save |
| `width` | The width in hexes of a map with no board file. | Lobby save |
| `height` | The height in hexes of a map with no board file. | Lobby save |
| `id` | The board's id, when the scenario has several boards. | - |
| `name` | The board's name, shown in the game. | - |
| `postprocess` | Changes made to the terrain after the board loads. | - |
| `embed` | Other boards placed inside this one, by board id and hex. | - |

## Keys of the options block

| Key | What it does | Written by |
|---|---|---|
| `file` | A game options file beside the scenario. Without it the reader's own saved options are used. | Lobby save |
| `on` | Game options to switch on, by their option names. | - |
| `off` | Game options to switch off, by their option names. | - |
| `locked` | Game options the player may not change. | - |

## Keys of the planetary conditions block

| Key | What it does | Written by |
|---|---|---|
| `temperature` | Degrees Celsius. | Lobby save |
| `gravity` | Gravity in G, such as 1.0. | Lobby save |
| `pressure` | vacuum, trace, thin, standard, high or very high. | Lobby save |
| `taint` | breathable, or a tainted or toxic atmosphere. | Lobby save |
| `light` | none (day), dusk, full moon, moonless or pitchblack. | Lobby save |
| `weather` | none, or a kind of rain, snow, hail or sleet. | Lobby save |
| `fog` | none, light or heavy. | Lobby save |
| `emi` | true: electromagnetic interference. | Lobby save |
| `blowingsand` | true: blowing sand. | Lobby save |
| `terrainchanges` | true: weather changes the terrain during play. | Lobby save |
| `wind` | The wind; see the wind keys. | Lobby save |

## Keys of the wind block

| Key | What it does | Written by |
|---|---|---|
| `strength` | none, light gale, moderate gale, strong gale, storm, tornado or tornado f4. | Lobby save |
| `minimum` | The weakest the wind may become. | Lobby save |
| `maximum` | The strongest the wind may become. | Lobby save |
| `direction` | N, NE, SE, S, SW, NW or random. | Lobby save |
| `shifting` | true: the wind direction may change. | Lobby save |

## Keys of an objective

| Key | What it does | Written by |
|---|---|---|
| `name` | What the objective is called. | Scenario Editor |
| `at` | The old way to give the flag's hex: [column, row] counted from 0. Use hex in new files. | Scenario Editor |
| `hex` | The hex the flag stands on as the board shows it: [column, row] counted from 1, or the hex number in quotes. | Scenario Editor |
| `x` | The flag's column, counted from 0; used with y in place of at. | - |
| `y` | The flag's row, counted from 0; used with x in place of at. | - |
| `vp` | The victory points the objective is worth; 1 when missing. | Scenario Editor |
| `controlRadius` | 0 to 2: how far from the flag a unit may stand and hold it. | Scenario Editor |
| `scheme` | How it scores: standard, raid, hold, defend, capture or scan. | Scenario Editor |
| `payout` | When a raid or scan objective pays its points. | - |
| `turns` | How many turns a hold objective must be held. | - |
| `counting` | Whether hold turns count consecutive or cumulative. | - |
| `grip` | The owner's starting grip on a defend objective. | - |
| `drain` | How fast enemies drain a defend objective's grip. | - |
| `points` | The progress a capture objective needs. | - |
| `rate` | How fast a capture objective gains progress. | - |
| `reveals` | A note shown to the side that scans the objective. | - |
| `destructible` | false: the objective cannot be destroyed. | - |
| `variants` | Any of potential, false, fragile and mobile. | - |

## Keys of a carryable object

| Key | What it does | Written by |
|---|---|---|
| `name` | What the object is called. | - |
| `weight` | The object's weight in tons. | - |
| `at` | The hex the object lies on, as [column, row] counted from 0. | - |
| `hex` | The hex the object lies on as the board shows it: [column, row] counted from 1, or the hex number in quotes. | - |
| `x` | The object's column, counted from 0. | - |
| `y` | The object's row, counted from 0. | - |
| `status` | invulnerable: the object cannot be destroyed. | - |

## Keys of a victory level

| Key | What it does | Written by |
|---|---|---|
| `upTo` | The highest victory point total this level covers. | - |
| `name` | What the level is called. | - |

## Blocks this page does not list key by key

These have their own small language, described in `ScenarioV2 HowTo.mms`: messages, triggers, victory conditions, events, hex areas, board post-processing and embedded boards. Critical hits, ammo, bombs and pilot abilities are lists keyed by location or by name.
