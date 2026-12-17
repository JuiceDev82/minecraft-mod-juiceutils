# Juice Client

A client-side Fabric mod for Minecraft Java 26.2, with Block and Entity ESP and a set of quality-of-life tools. The ESP
highlights the blocks and entities that match rules you choose, such as light sources or combinations of blocks, and
the chunks they're in, with tracer lines to them. That makes player bases easy to find.

Juice Client was called Base Tracer before 1.0.4. Your settings, exports and keys carry over: remove the old
`basetracer` jar from your `mods` folder when you add this one.

Because the mod is client-only, it works on any server. The server doesn't need it installed.

## Features

- **Block and Entity ESP:** highlights chunks and blocks that match your rules, such as light sources or player-made blocks, with tracer
  lines and labels pointing to them. Each block is highlighted along its own shape, so a torch shows just the torch,
  and entities that match a rule are outlined along their shape. Rules are listed highest priority first, and the
  Highest Priority tracer target draws one tracer to the closest find of your highest priority rule. Close-up
  highlights fade so they don't cover what you're looking at, but stay when the block is behind a wall. One switch at
  the top of the section turns it all off, labels and tracers included. Far off, labels of the same rule that would
  overlap join into one, with how many chunks it stands for and their items added up, and split apart again as you
  get closer. Labels of different rules are never joined.
- **Mobs and players:** outlines hostile mobs and other players along their shape. Warns you when a hostile mob is
  close; piglins and zombified piglins only count when they're aggressive. A message and a ding tell you when a player
  comes into or goes out of range.
- **Friends:** players on your friends list are outlined and traced in green, everyone else in yellow (both colors can
  be changed). Friends can be left out of the range alerts. Add them under Players in the settings, picking from who's
  online or typing a name, or with `/jfriend add <name>`, `/jfriend remove <name>` and `/jfriend list`.
- **Auto Log Out:** leaves the server as soon as another player is in range, as far as the server shows players to you.
  Friends don't count. Off by default. Turns itself off once it has logged you out, so you can rejoin even with someone
  still there.
- **Logout Spots:** marks where another player in range left the game with an outline of where they stood, their name
  and how long ago. The mark goes when they come back or you change world.
- **Enemy Info:** shows above other players, and the mobs on your Mobs list, their health in hearts, with absorption in
  gold, and what they hold and wear, each item with its durability bar. Players and mobs can each be turned off.
- **Trap ESP:** marks holes 1 to 3 blocks across that you could walk into and that drop straight down 10 blocks or
  more, such as fall traps. The entrance must be closed in all round, as a hole dug in a floor, but further down the
  drop can widen out, under a covered-over part or into a cave. The drop off a cliff or beside a bridge has nothing
  round it, so it isn't marked. The opening is filled in orange and drawn through walls and trees, with how deep it is. Out in
  the open it reaches 64 blocks, on any hill and under leaves; under a roof, as in the Nether or a cave, 40 blocks
  around your own level. Water, cobwebs, powder snow or ladders in the drop, or slime at the bottom, make it safe, so
  it isn't marked, unless another part of the hole still has a bad fall; lava at the bottom is marked. It's under Traps in the ESP section, where the range, depth and color can be
  changed.
- **Mob Tracers:** draws a red line, through walls, to every mob of the types you choose under Traced Mobs, up to the
  64 nearest. The list is separate from the outlined mobs, and the color can be changed.
- **Items:** labels dropped items and outlines them along their shape, with the label in the outline color.
- **Name Tags:** shows the name above the entities and blocks you choose, such as "Acacia Boat" above a boat.
- **X-Ray:** shows only the blocks you choose.
- **Full Bright:** lights everything as if in daylight, in caves, at night and in the Nether, and takes away the
  darkness and fog of the Blindness and Darkness effects. The sky and fog are brightened as with Night Vision, so the
  horizon doesn't fade into black at night. With a shader pack, it brightens as far as the pack does for Night
  Vision, through a hidden Night Vision effect only you see. Mobs still spawn by the real light.
- **Free Look:** moves the camera around without turning your character.
- **Zoom:** hold `Z` to zoom in, 4x by default, with the mouse turning slower to match. While it's held, the mouse
  wheel zooms further in or back out instead of changing your hotbar slot. Each press starts again from your chosen zoom.
- **Trajectories:** shows the path of what you're about to throw or shoot, with an X where it lands: ender pearls,
  snowballs, eggs, splash and lingering potions, bottles o' enchanting, wind charges, a bow being drawn, a loaded crossbow
  and a trident being readied. A mob or player it would hit is outlined.
- **Auto Clutch:** breaks a long fall, over 10 blocks by default. With a water bucket, cobweb or hay bale in your hand
  or anywhere in your hotbar, chosen in that order, it's placed on the block you're about to land on, then you're back
  on the slot you had. A shorter fall is broken too when it could kill you. A hay bale only softens the fall.
- **Stack Boss Bars:** boss bars with the same name show as one, such as "Wither x3", instead of filling the screen.
- **Armor Status:** shows the armor you wear in slots beside the offhand slot, each with roughly how much durability
  it has left, in place of the armor bar above the hearts.
- **Enchantment Descriptions:** enchanted books and enchanted gear show what each enchantment does under its name,
  for all the vanilla enchantments.
- **Map Preview:** hovering over a filled map shows a picture of it, in your inventory or any chest, shulker box or
  other storage. Maps the server hasn't sent you yet (carry one once to load it) say so instead.
- **Smart Tool:** switches to the best hotbar tool for the block you're mining, after a short delay to ignore misclicks. It
  prefers Silk Touch for glass and ender chests, uses shears (or else a sword) on cobwebs, shears (or else your hand,
  to save durability) on wool, an axe on boats and a pickaxe on minecarts, and when you let go switches back to
  what you held before, unless it switched to a mining tool from another one or from an empty hand: from a pickaxe to a
  shovel, the shovel stays in hand until a block needs the pickaxe. Mining tools are pickaxes, shovels, axes, hoes and
  shears.
  With Right Click Activate, right-clicking a block that needs an item switches to it: flint and steel, or a fire
  charge, for TNT and for the inside of a finished nether portal frame, and an eye of ender for an empty end portal
  frame; other obsidian, as when building, is left alone. Right-clicking water or the top of ice places a boat, a plain
  one before a chest boat, unless you hold something that works on water, like a bucket, or a block to place on the
  ice. From your inventory, it's moved into the hotbar while you stand still. Sneak to place a block against it instead.
- **Lava Guard:** won't break a block with lava above it, behind it or beside it, or below it when you stand on it,
  so mining through the Nether doesn't let lava out onto you. It says where the lava is, with a pop. Let go and click
  the block again within two seconds to break it anyway; holding the button down never does. Nothing is sent to the
  server for a stopped block.
- **Fall Guard:** works like Lava Guard for the block you're standing on: it won't break it when there are 10 or more
  blocks of air under it. Standing over the edge of another block, or with water, a cobweb or powder snow in the drop,
  it breaks as usual. The floor up to 3 blocks ahead of where you face is watched the same way, so mining the ground in
  front while running doesn't open a hole you run into. Click again within two seconds to break it anyway.
- **Hotbar Fill:** assign each hotbar slot something to keep in it under Hotbar Slots: a sword, axe, pickaxe, shovel,
  hoe, mace, spear, bow, crossbow, trident, food, golden apples, ender pearls, wind charges, rockets, a water bucket,
  cobwebs, potions, a totem, blocks or torches, or one item you choose, such as steak. Once an assigned slot has been
  empty for the chosen time, the best match in your inventory is moved into it: the best sword or tool, never a nearly
  broken one, the most filling food, a golden apple before an enchanted one, the blocks quickest to break (netherrack
  or dirt, then stone, then wood or cobblestone, and obsidian last; of equal blocks, the same as before), and for potions the same
  kind as was there before. From Hotbar assigns every slot from what's in it now. Items are only moved while you stand
  still, and Auto Eat, Auto Gap and Right Click Activate leave an assigned slot free for what it's kept for.
- **Hotbar Swap:** Hotbar Slots has two bars, A and B. The Hotbar Swap key (unbound by default, set it under Controls)
  switches between them: each slot the other bar assigns gets its best match from your inventory, and what was there
  goes back into the inventory. Slots the other bar leaves unassigned stay as they are, so a sword both bars use can
  stay put. Hotbar Fill then keeps the bar in use filled.
- **Auto Eat:** eats the best food in your hotbar when your hunger drops to a level you choose, or when your health is
  low. When your hotbar runs out of food, it moves the best food from the rest of your inventory into it once you stand
  still, as moving items while running gets you held back on many servers. While a hostile
  mob is within 10 blocks, by default, and not behind a wall, it waits, and stops a meal it's eating, as eating slows you down.
  It doesn't eat while you sprint, though walking is fine, and setting off at a sprint stops a meal.
- **Auto Gap:** at or below 5 hearts, by default, without Regeneration, eats a golden apple from your hotbar for its
  Regeneration, then goes back to your slot. An enchanted golden apple is only eaten when there's no golden apple. It
  comes before Auto Eat, stopping a meal partway through for the apple, and doesn't wait for mobs nearby. With none in
  your hotbar, one is moved in from your inventory then, once you stand still: into an empty slot, or in place of the least useful thing there, like Auto Drop junk or blocks, which goes
  where the apple was. The item in your hand, weapons, shields, totems, pearls, potions, water buckets and Anti Drop
  items are never moved out. Auto Eat only eats golden apples for hunger when there's no other food.
- **Auto Totem:** keeps a totem of undying in your offhand, waiting a time you choose after one pops. A shield in your
  offhand stays until you take it out, unless your health drops below a level you choose. Then the shield goes back
  once your health and hunger are full again, at least 15 seconds have passed and you're standing still. If the server
  undoes either swap, it's done again.
  A fall that could kill you, or one into lava from any height, also puts a totem in straight away, long before you land.
  While you're moving or falling, a totem in your hotbar goes in the way the swap-hands key does it, since many
  anticheats undo inventory moves made then; your slot in hand comes back straight after. To have one ready while a
  shield is in your offhand, one totem is kept in your hotbar, moved there while you stand still (Spare Totem In
  Hotbar). Standing still, or with no totem in the hotbar, it goes in through the inventory as before.
- **Elytra Swap:** `B` swaps between an elytra and your best chestplate. From your hotbar it's put on the way
  right-clicking it does, which works while flying or falling, and your slot in hand stays the same; from the rest of
  your inventory, it goes through the inventory.
- **Auto Swim:** swims as soon as your head is underwater and you move forward, without holding sprint. The game stops
  swimming as usual when you stop moving, climb out or are too hungry to sprint.
- **Auto Clicker:** clicks the left or right mouse button for you, each time after a new random wait of up to the time you
  choose, from 0.1 seconds to 5 minutes. Start and stop it in the settings or with its own key, unbound by default. It
  waits while a screen is open, and stops when you click the left or right mouse button yourself or leave the world.
- **Auto Armor:** wears the best armor in your inventory, counting protection enchantments, one piece every half second.
  While an elytra is on, no chestplate goes on. Anything with Curse of Binding is never put on.
- **Auto Drop:** drops the items you choose, such as junk picked up while mining, once you've stood still for half a
  second with them in your inventory. One stack goes every half second. Choose them under Auto Drop Items. An item set
  to Keep 1 Stack or Keep 2 Stacks only goes while you keep that many full stacks of it, so one stack is 64 cobblestone
  or 1 boat. Of things that wear out, the least worn stay. Shulker boxes, bundles and anything enchanted or renamed are never thrown out as extras.
- **Anti Drop:** stops the items you choose from being thrown out by mistake, with the drop key or by clicking outside
  your inventory. They can still go in chests and other containers, and blocks can still be placed. Choose them under
  Anti Drop Items.
- **Set All:** in Auto Drop Items, Anti Drop Items and the other searchable lists of items, blocks, mobs and sounds,
  search for something like "stairs", then use the All buttons beside the search box to set everything it found at once.
- **Auto Weapon:** when you hit a mob or player, switches to the best sword in your hotbar, or the best axe if you have
  no sword. Sharpness counts, and Smite or Bane of Arthropods against the mobs they work on. Switches back after a time
  you choose without hitting anything.
- **Quick Use:** one key throws an ender pearl, drinks a potion or eats an enchanted golden apple, then switches back to
  your previous item.
- **Take All / Put All:** buttons on chests, barrels, shulker boxes, hoppers, dispensers and droppers to move everything
  in or out. While Auto Drop is on, Take All leaves the items on its list, and takes only as many stacks as are kept of those set to Keep 1 Stack or Keep 2 Stacks. Put All can include the hotbar, and it can move only the items on your list or everything except them.
  Partial stacks of the same thing are gathered into one with a double-click first and moved as one stack, unless the
  other side has some of it too, since a double-click would take from there as well.
- **Sort:** buttons on storage screens and in your inventory that sort by type, by most items or by value, joining
  partial stacks and leaving your hotbar alone. Stacks are picked up and put down one click at a time, like by hand.
  The small button beside Sort changes the order. By type, things are grouped as armor, weapons, tools, wood, stone,
  food, farming, ores and minerals, nature, colored blocks, redstone, utility, potions and mob drops. Their order can
  be changed under Sort Group Order. Under Sort Priorities, you can choose items that always go to the
  front or the back.

- **Chat:** hides messages holding words or phrases you choose, such as `[AD]`, in any case. A message that comes
  again straight after itself shows once with a count, such as `(x3)`. Timestamps can go before each message.
- **Chat Keys:** five keys that each write a message or command you choose, such as `/sell`, set under Chat Keys in
  the Chat section. Each one sends it straight away, at most once a second, or opens the chat box with it written in
  to finish first. Bind them in the Keys section; by default they only work with Ctrl held, so Ctrl and the key runs
  one. A Juice Client key on the same key gives way while Ctrl is held: with Full Bright on `H` and a chat key on `H`
  too, `H` toggles Full Bright and Ctrl and `H` runs the chat key. What the game's own keys do still happens, so Ctrl
  and `S` also steps back.
- **Mute Sounds:** pick sounds to silence under Muted Sounds, such as "Something fell", the thud of a big fall. Every
  sound in the game is listed by its subtitle and id, and the ones heard in the last two minutes come first, so the
  easiest way to find one is to hear it, then open the list.
- **World Copy:** Copy World, in the settings or with `/copyworld`, copies the world round you to vanilla structure
  files: 32 blocks out each way and 32 below and above your feet by default, up to 96 out and any height, or the whole
  height of the world with Full Height (`/copyworld full`). A big copy is read a batch at a time, with its progress over
  the hotbar, and written away from the game, so the game keeps going. Signs, banners, item frames, paintings and armor
  stands go in, and what's in every chest, barrel, shulker box or the like you've opened since joining; mobs don't.
  Paste World, or `/pasteworld`, places a copy round you, where you stood when you made it, in a single player world.
  Each copy is a folder in `juiceclient-world-copies` in the game folder, in pieces of up to 64 blocks each way, named
  by where they start; each can be placed with `/place template` too, copied into a world's
  `generated/minecraft/structure` folder.

## Default keys

| Key | Action |
| --- | --- |
| `=` | Toggle Juice Client |
| `L` | Open the mod's settings |
| `R` | Toggle Free Look |
| `X` | Toggle X-Ray |
| `G` | Toggle Full Bright |
| Middle mouse button | Quick Use |
| `Z` (hold) | Zoom |
| `B` | Swap elytra and chestplate |

`L` is also the game's Advancements key; while they share it, `L` opens the mod's settings. The middle mouse button is
also Pick Block: Quick Use takes it, except in creative, where it picks blocks. Each settings section also has its own on/off key, unbound by default, shown next to
its title in the settings. Searching "Juice Client" under Options → Controls lists all of the mod's keys.

The mod keeps a copy of its keys in `config/juiceclient-keys.properties`. The game forgets a mod's keys when it's
started without that mod, so after playing without Juice Client for a while, its keys are put back from the copy.

You can change these in the Keys section of the mod's settings, or under Options → Controls. In the settings, click a
key and press the new key or mouse button, or Escape to unbind it. A key the game or another key also uses shows in
gold, with what shares it. Every feature can be adjusted or turned off in the mod's settings, which
open from [Mod Menu](https://modrinth.com/mod/modmenu) or with `L`.

## Saving your settings

**Export Settings**, at the top of the mod's settings, saves everything to a file in `config/juiceclient-exports`. That
includes every option, your base rules and lists, and the mod's keys. **Import Settings...** lists those files and loads
the one you click. Your settings from just before the import are saved there too, as `before-import_...`, so an
import can be undone. Copy the files to another computer to take your setup with you.

## Installing

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer for Minecraft 26.2.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) in your `mods` folder.
3. Download `juiceclient-<version>.jar` from the [Releases](../../releases) page and put it in your `mods` folder.
4. Optional: add [Mod Menu](https://modrinth.com/mod/modmenu) to open the settings in game.

The mod requires Java 25.

## Building

```sh
./gradlew build
```

The jar is written to `build/libs/`. To run the in-game tests, use `./gradlew runClientGameTest`.

## License

[CC0 1.0](LICENSE)
