# Mob Rewind: Ice and Fire

## Pixie

Find small villages in new Roofed Forest chunks with structures enabled. Pixies leave their houses
and fly near the ground. Drop a cake to tame one. Right-click to toggle sitting. Sugar heals five health.
A nearby tamed Pixie gives its owner a color-dependent effect every four seconds.

Wild Pixies can take one stack from the main inventory. Hotbar slots, armor and non-stackable items are safe.
Hitting the thief can knock the stack loose. Catching it in an empty jar makes it drop the stolen stack.

Craft an empty jar with glass around the outside of a crafting grid, replacing the top middle glass
with a plank. Place a filled jar and right-click after 24,000 loaded ticks to collect Pixie Dust, or put a hopper under it.
Normally, breaking the jar releases the Pixie. To craft a house, put a red mushroom above a U of five planks.

With Adventura Arcana Core, breaking a jar returns it with the Pixie inside. Sneak and right-click
with the filled jar to release it. In Adventura Arcana, the jar recipes make the Biomes O' Plenty
Empty Jar. Use it on a wild Pixie to catch it. If you held one jar, the filled jar replaces it in
your hand. With a stack, the filled jar goes into your inventory or drops if your inventory is full.
Old BoP Pixie jars release a pink Ice and Fire Pixie.

These switches under `patches` in `config/adventuraarcanacore.cfg` default to on. Match them on both sides
and restart after changing them.

* `iceAndFirePixieJars` enables the corked jar model, light and sneak release.
* `sharedCritterJar` uses the same BoP Empty Jar for Pixies, Twilight Forest fireflies and Eyes in
  the Shadows. You still need invisibility to catch Eyes. Craft an old empty jar alone to convert it.
* `preferIceAndFirePixies` blocks BoP Pixies, including ones loaded from saves. Turn it off before
  opening a world if you want to keep its BoP Pixies.

## Mounts

| Creature | Where | Tame | Breed |
| --- | --- | --- | --- |
| Hippocampus | Oceans | Feed kelp or raw fish. Each feeding has a one in three chance. | Feed prismarine crystals or nether quartz. |
| Hippogryph | Mountains | Right-click with rabbit feet or raw chicken, or drop them nearby. Taming takes four to eight feedings. | Feed rabbit stew or mushroom stew. Throw the egg to hatch it. The foal is yours. |

Hold any of these plants to lure a Hippocampus. Right-click to feed it for the same taming chance as raw
fish. Each feeding restores five health.

* Biomic Kelp, Kelp Plant and Sea Palm
* Plant Mega Pack Green Giant Kelp, Yellow Giant Kelp and Tangle

Hearts signal a successful tame. A newly tamed Hippogryph sits down.
Aim at the body and right-click an adult you own with a saddle, chest or armor to equip it.
In Creative, the saddle stays in your hand. Switch to an empty slot to ride.
Sneak and right-click with an empty hand to open the equipment screen. A chest adds 15 slots.
Hippocampi use horse armor.
For Hippogryph armor, put a feather on each side of iron, gold or diamond horse armor.
Sneak and right-click with shears to remove all equipment and cargo.

* Use a stick to toggle staying. Sneak and use the stick on a Hippogryph to set or clear its home.
* Right-click a saddled adult with an empty hand to mount. Steer with movement keys and look where you want to go.
* Hold Jump to ascend or take off. Hold Descend on Mount (X by default) to dive or land. Sneak to dismount.
* A ridden Hippocampus gives the rider Water Breathing.
* Tame Hippogryphs told to wander hunt livestock. Turn this off with `tameHippogryphsHunt`.
* Feed an injured Hippogryph meat to heal it. A glistering melon turns it into the Dodo variant.

With An Extra Touch and Shoulder Surfing, you can orbit a stationary mount in decoupled camera mode.
Press forward to turn and ride in the direction the camera faces. Even Mo' Bends adds a seated pose
with the rider's hands on the reins. These integrations are optional.

## Amphithere

Look in jungles. Shoot a flying wild adult to bring it down, then right-click with an empty hand.
Stay mounted for 20 seconds despite the bites. Dismounting resets training. No saddle is needed.
Use the flight controls above. Sneak and right-click empty-handed to cycle wander, sit and follow.
Use a stick to set or clear home. Cocoa beans heal and cookies are breeding food.

## Cockatrice

Wild Cockatrices live in savannas. At a distance their gaze causes Wither, Slowness and Nausea.
Break line of sight or look away to stop it. They bite at close range. To tame one, survive a total
of 50 seconds of mutual eye contact with the same bird. Feed seeds or rotten flesh to heal it.
Right-click empty-handed to issue orders, including patrol. Sneak and right-click to set home.

For protection, craft a Blindfold with one leather between two strings in a row. Equip it as a helmet.
It causes Blindness and prevents the gaze from damaging or taming through eye contact. The bird can
still chase and bite you.

Chickens can also lay a Rotten Egg. Throwing one has a one in four chance to hatch a tame chick.

## Stymphalian Birds

Swamp flocks attack players, villagers and golems. Expect two volleys of four feathers per attack
and pecks at close range. Killing a bird can send the rest of the flock fleeing.

Flocks are placed with new swamp chunks and don't despawn. Birds drop feathers for arrows and other gear.

## Ghosts and Trolls

Graveyard Soil spawns Ghosts at night. Look for small graveyards in plains and forests.
Ghosts pass through walls and fade in direct daylight. Some player deaths after PvP can also leave a Ghost.
Opening the graveyard's cursed chest calls one.

Forest, mountain and frost Trolls live underground. Arrows bounce off. Move out of reach when a Troll
raises its weapon. Lead one into daylight to turn it to stone. Hit the statue ten times with a pickaxe.
Silk Touch recovers a placeable statue. A Troll that can't reach you smashes the wall between you.

## The Dread

Look for Liches in snowy biomes. They summon reinforcements, shoot homing skulls and raise slain
creatures. Their minions can raise victims too. The Dread include Thralls, Ghouls, Beasts, Scuttlers,
Knights and Horses. Spawn a Knight next to a free adult Dread Horse to see it mount.
Liches killed by players have a one in three chance to drop a Dread Key. Look for a Mausoleum on
snowy land in new Overworld chunks. Right-click the central lock on the wooden gate with the key.
The Mausoleum has two floors with 18 chests and 13 Dread spawners. The gate stays open once unlocked.
Its natural blocks can't be mined.
The Dread notice and chase prey from 128 blocks, Scuttlers from 12. Lower `dreadRange` in the `creatures`
config section if that is too far.

## Hydras

Look for a grass-covered mound with an open entrance in new swamp chunks. A Hydra guards a chest
inside. It bites up close and spits poison at range. Aim for the same head or neck until it comes
off. One neck can regrow at a time. Keep the Hydra burning when the five-second countdown ends.
Otherwise two heads grow back in place of one, up to nine. Kill it while it has just one head.
A Hydra Heart grants Regeneration while in your hotbar. The effect gets stronger as health falls.

## Sea Serpents

Ocean chunks can generate a Sea Serpent in one of seven colors. Ancients are larger and have an
extra layer of markings. Watch for bites, bubbles and splash damage after a breach. You can hit a
Serpent along its neck and tail. Drops include teeth and scales matching the Serpent's color.

By default both encounters generate at least 1,000 blocks from world spawn. The distance and the
two generation chances are configurable. Hydras also require structures to be enabled.

## Myrmex

Look for a resin-lined entrance in a desert or jungle. The underground hive has a queen, nurseries,
food rooms and long tunnels. Workers gather items and crops, store them in cocoons and carry the brood.
Soldiers defend the colony and escort others. Sentinels hide outside, grab prey and hold it.
Royals fly under open sky and can pair there. A pair that lands and stays together produces a Queen,
who digs a new nest in clear grass or sand. Both `mobGriefing` and `royalNests` must be on.
The Swarm item calls five temporary allies and has a 90-second cooldown.

Drop matching jungle or desert resin near a Worker. Each piece collected adds five reputation with
that hive. Sneak and right-click an adult with an empty hand to check your reputation.

| Reputation | Effect |
| --- | --- |
| 25 | The colony stops treating you as an intruder. |
| 50 | Right-click an adult to trade. |
| 75 | Right-click an adult with a matching Myrmex Staff to bind it. |

Use the bound staff to open the room editor. It lists the rooms and adds a food room, nursery, entrance
or other room where you stand, removes rooms, and turns egg laying on or off. Each caste has its own trades.
Place eggs under cover. By default they hatch after 3,000 loaded ticks,
then spend 35,000 ticks each as a larva and a pupa. A Queen egg can start a new colony.

## Dragons

Look for surface roosts and underground dens in newly generated Overworld chunks with structures
enabled. By default they generate at least 1,000 blocks from spawn. Snowy biomes have Ice Dragons.
Savannas, jungles and mesas have Lightning Dragons. Other eligible land biomes have Fire Dragons.

Right-click a dead dragon with an empty hand to harvest it. Before the skeleton is exposed,
you can use empty glass bottles to collect blood instead. Each bottle replaces one harvest.
Switch back to an empty hand before the skeleton appears to recover the heart and, from a
stage 4 or 5 female, an egg. Keep harvesting the skeleton for bones and finally the skull.

Use the egg on a block next to the incubation space.
The hatchling belongs to the player who placed the egg. Incubation takes 7,200 loaded ticks
in the correct conditions, about six minutes at 20 ticks per second.

| Dragon | Incubation | Breeding food |
| --- | --- | --- |
| Fire | Fire on netherrack | Fire Stew |
| Ice | Place in water and wait for it to freeze. Leave space above the ice. | Frost Stew |
| Lightning | Rain under open sky in a biome that gets rain | Lightning Stew |

Breaking the ice before hatching releases the egg. When it hatches the ice turns back into water.

Feed meat to restore hunger and health. Ice Dragons also eat fish. Dragon Meal adds a day of growth.
Sickly Dragon Meal stops growth permanently. A new stage starts every 25 days up to stage 5.
Feed a male and a female of the same element at stage 4 or higher to breed them. Keep them within
35 blocks of each other and in sight. The egg appears by the mother after three seconds.

* In Creative, use Creative Dragon Meal to tame a wild dragon.
* Use a Dragon Command Staff to cycle between wandering, sitting and following. Sneak with the staff
  to set or clear home.
* Sneak and right-click with an empty hand to open the equipment screen.
* Right-click your stage 1 dragon with an empty hand to carry it on your shoulder. Press X to
  put it down. You can carry one at a time. The dragon gets down when it reaches stage 2.
* Right-click a stage 3 or older dragon with an empty hand to ride. Hold Jump to fly, X to descend,
  R to breathe and G to bite. Sneak to dismount.
* The Dragon Flute calls down every flying pet you own within 8 chunks.
* Right-click with dragon armor to equip the head, neck, body or tail. Sneak and use shears to remove it.
* Use an empty Dragon Horn on your unmounted dragon to store it. Use the horn on top of a block
  with enough room to release it.
* Ice Dragons can swim underwater. Press X to dive and Jump to rise. Keep holding Jump to take off.

Wild dragons fight with bites, tail, wings, roars, charges and breath, and pick up small prey.
Breath burns, freezes or shocks the ground, which recovers with time. Dragons break weak blocks in their way.
`mobGriefing`, `dragonGriefing` and `breathChangesTerrain` control this. Ice breath freezes its victims in place.
Taking gold from a dragon's hoard or opening its chests makes it angry.

Craft a Summoning Crystal from Dragon Blood, an ender pearl, a diamond and an emerald in any order.
Use the crystal on your dragon of the matching element. Right-click the top of a block with room for
the dragon to recall it in the same dimension. Remove riders and leashes first. A successful recall
clears the binding so you can reuse the crystal. If the server disables `chunkLoadSummonCrystal`,
the dragon must already be in a loaded chunk.

## Dragonsteel

Build a 3 by 3 by 3 Dragonforge with eight Dragon Bone Blocks, seventeen matching Dragonforge Bricks,
one Core and one Input. The Input can face any horizontal direction. Use one element throughout.

~~~text
Bottom    Middle    Top
D B D     B B B     D B D
B B B     B C B     B B B
D B D     B I B     D B D
~~~

D is a Dragon Bone Block, B a brick, C the core and I the input. Right-click a brick or the input
to open the forge. Insert iron and matching Dragon Blood. Sit an awake, tame dragon of that element
at stage 2 or higher near the input, with a clear path from its mouth. A rider can also aim breath
at the input. One ingot takes 1,000 heated ticks. Hoppers can supply ingredients or extract finished
ingots through the input.

Use Dragonsteel for swords, tools, player armor and dragon armor. Tool handles use Witherbones.
Player armor values are scaled for 1.7.10. A complete Dragonsteel set provides 22 armor points.

### Dragonforge scripts

With MineTweaker 3 or CraftTweaker installed, use `mods.iceandfire.DragonForge` in a `.zs` file
under `scripts/`. The mod provides this class directly. It works alongside ModTweaker.

This example replaces the Fire Dragonsteel recipe with a batch of four ingots. It takes two gold
ingots and three bottles of Fire Dragon Blood, then needs 400 heated ticks.

~~~zenscript
import mods.iceandfire.DragonForge;

DragonForge.removeRecipe("fire", <mobrewindiceandfire:dragonsteel_fire_ingot>);
DragonForge.addRecipe("fire", <mobrewindiceandfire:dragonsteel_fire_ingot> * 4,
    <ore:ingotGold> * 2, <mobrewindiceandfire:fire_dragon_blood> * 3, 400);
~~~

* Use `"fire"`, `"ice"` or `"lightning"` for the first argument. The forge and dragon must still match.
* `addRecipe(element, output, left, right, ticks)` accepts an item or Ore Dictionary entry in either
  input slot. The right slot can take something other than blood. Both inputs are consumed.
  Each amount must fit in one stack. Ingredient transformations such as `.reuse()` are unsupported.
  Leave off `ticks` for 1,000 heated ticks.
* `removeRecipe(element, output)` removes all matching outputs for that element.
  `DragonForge.removeAll("ice");` clears the Ice Dragonforge recipes only.
* Scripts run in order. The last recipe added takes priority when inputs overlap.
  Remove the original first to keep NEI from showing both.
* The `forgeByproducts` setting separately controls ash and dragon ice for unmatched inputs.
  Turn it off if you want the forge to leave all unmatched items alone.

Run `/mt reload` and reopen NEI to see the changes. Check the MineTweaker log for invalid recipes.

If GTNH CraftTweaker 3.4.8 cannot resolve even `<minecraft:diamond>`, check the log for
`MineTweakerRegistry not found, skipping`. That build loads an IC2 crop class while registering
item references. In a minimal pack, installing IC2 restored those references.

## Armor from mob drops

Craft each piece in the usual armor pattern with scales or leather of one color. Repair it with
the same material. You can mix colors and materials when wearing the pieces.

| Material | Armor points for a full set | Effect |
| --- | --- | --- |
| Sea Serpent scales | 19 | Tide Guardian armor gives Water Breathing and one level of Strength per piece when wet. |
| Troll leather | 17 | Reduces projectile damage. |
| Dragon scales | 20 | Reduces direct damage from dragon breath. |
| Dragonsteel | 22 | Also reduces direct damage from dragon breath. |

For the last three rows, the helmet and boots each reduce the listed damage by 10%, leggings by 20% and chestplate by 30%.
The full 70% bonus applies before normal armor. Breath protection does not prevent bites or burning.

## Gear from drops

* Dragon bones: sword, tools, bow and arrows. Add Dragon Blood to the sword for fire, ice or lightning.
* Myrmex chitin: tools and armor in desert and jungle colors. Stingers make better swords.
* Special arrows from Stymphalian, Amphithere, Sea Serpent and Hydra drops.
* Legendary weapons: Tide Trident, Phantasmal Blade, Cockatrice Scepter, Pixie Wand, Feather Dagger and Bundle,
  Macuahuitl, Talon Sword and Hippocampus Slapper. Their tooltips say what they do.
* Skulls go on floors and walls. Sneak and right-click to turn one, hit it to take it back.

NEI shows the recipes, what each Dragonforge makes, and notes on eggs, blood, stews and skulls.

## Materials, chains and scribes

Silver and copper ore generate everywhere, sapphire in snowy biomes. Silver weapons hurt undead more.
Coins stack into piles of eight layers. Podiums display any item, dragon eggs included.
Fire, Frost and Lightning Lilies grow in warm, snowy and savanna biomes and go into the breeding stews.

Use a Chain on a mob to lead it, then on a wall to tie it there. A Sticky Chain can also tie two mobs together.

Scribes are villagers with their own houses in new villages. They trade in Ice and Fire goods.
The mod also has a page of achievements.

## Optional integrations

* An Extra Touch adds camera shake to dragon calls, hurt and death sounds, and to Sea Serpent and Troll roars. Its sound settings take priority.
* Nimble Spiders lets Dread Scuttlers and adult Myrmex climb walls and ceilings.
  Royals switch back to flight under open sky. Swarmers keep flying.
* With Supernova, eyes, dragon breath, Pixie jars, Myrmex resin and active Dragonforges cast colored light.
* Biomic swamps and SaltyMod Salt Marshes qualify for Hydra lairs and Stymphalian Birds.
  Structure placement uses the dimension height. Tall Biomic terrain also raises the dragon den layer.
* Vintage Damage Indicators includes type defaults for these creatures. You can edit them in VDI.

## Flight animation

Flying creatures rise and dip with their wings. Riders and the camera follow the same motion.
To turn this off, set `B:flightBobbing=false` under `client` in `config/mobrewindiceandfire.cfg`
and restart the client. This has no effect on steering or server altitude.

## Content switches

Edit `config/mobrewindiceandfire.cfg` on the client and server, then restart both.
All switches below default to true. In `content`, set `B:enabled=false` to turn off gameplay.
Keep the mod installed to preserve registry IDs. Saved mobs return when you re-enable them.
Existing blocks and inventory items stay in the world. Back up your world before changing a pack.

| Switch in `content` | What it controls |
| --- | --- |
| `naturalSpawns` | Biome spawn lists and open-ocean Sea Serpent encounters |
| `structures` | New villages, graveyards, mausoleums, lairs, nests, dens and roosts |
| `spawnEggs` | Creative eggs, including dispenser use and changing mob spawners |
| `recipes` | Crafting recipes added by this mod |
| `equipment` | Armor, barding, weapons, tools and the blindfold |
| `dragonsteel` | Dragonforges, ingots, storage blocks and Dragonsteel equipment |

Use `mobs` to block a family from all spawn sources, including Just Another Spawner, commands,
eggs, summons and structures. A zero weight only affects the mod's own biome spawn list.
The family switches also cover related items and recipes. Shared ingredients stay available
when another enabled family needs them.

* `pixies`, `hippocampi`, `hippogryphs`, `amphitheres`, `cockatrices`, `stymphalianBirds`
* `ghosts`, `trolls`, `dread` (all Dread troops and horses), `myrmex` (all castes)
* `hydras`, `seaSerpents`, `fireDragons`, `iceDragons`, `lightningDragons`

For example, set `B:fireDragons=false` in `mobs` to disable Fire Dragons, their eggs,
roosts, dens and Fire Dragonsteel. Ice and Lightning Dragons keep their own settings.
Set `B:structures=false` in `content` to keep mobs and spawn eggs without generating structures.
Existing structures stay in place. Breeding eggs are separate from creative spawn eggs.

Four more sections switch single things:

* `structures`: `dragonDens`, `dragonRoosts`, `dragonSkeletons`, `graveyards`, `hydraLairs`, `mausoleums`,
  `myrmexHives`, `pixieVillages`, `scribeHouses`.
* `features`: materials (`silver`, `copper`, `sapphire`, `coinPiles`, `lilies`, `podiums`, `chains`), `scribes`,
  `achievements`, `creativeTabs`, weapon effects, Myrmex habits, each dragon attack and habit, and creature
  habits (`mountsFollowFood`, `mountsHeal`, `amphithereRoll`, `petsEatDrops`, `birdFlocks`, `pixiesMoveIn`, `pixieDustHoppers`,
  `cockatricesMeetEyes`, `trollsTurnToStone`, `ghostsFadeByDay`, `hydraRegrowth`, `seaSerpentAlarm`,
  `dreadLichSummons`, `dreadThrallArmor`).
* `items`: every item and block by name. One that is off has no recipe, use, drop or loot, and is hidden from
  the creative tabs and NEI.
* `client`: `customMainMenu`, `dragonCamera`, `dragonAutoThirdPerson` and `flightBobbing`.

The other sections hold numbers such as health, damage, ranges and generation chances.
Existing config files keep their old values when a default changes.

The `integrations` section controls `cameraShakes`, `mountCamera`, `coloredLights`, `biomic`,
`saltyMod`, `plantMegaPack`, `nimbleSpiders` and `critterJars`.
With the matching Adventura Arcana Core update,
turning off Pixies also stops Core from suppressing Biomes O' Plenty Pixies. The shared jar
still works for fireflies and Eyes in the Shadows.

## Testing

Use the spawn eggs or these commands in a test world. Summon the Hippocampus and Sea Serpent in open water.

```
/summon mobrewindiceandfire.pixie ~ ~2 ~3
/summon mobrewindiceandfire.hippocampus ~ ~ ~4
/summon mobrewindiceandfire.hippogryph ~ ~ ~5
/summon mobrewindiceandfire.myrmex_queen ~ ~ ~5
/summon mobrewindiceandfire.fire_dragon ~ ~ ~8 {AgeTicks:1200000}
/summon mobrewindiceandfire.ice_dragon ~ ~ ~8 {AgeTicks:1800000}
/summon mobrewindiceandfire.lightning_dragon ~ ~ ~8 {AgeTicks:2400000}
/summon mobrewindiceandfire.hydra ~ ~ ~8
/summon mobrewindiceandfire.sea_serpent ~ ~ ~12 {Scale:6f,Ancient:1b}
```

Spawn weights, village frequency and Pixie theft are in `config/mobrewindiceandfire.cfg`.
Restart after editing. For automated checks run
`VERSION=0.0.1 ./gradlew runServer -PgameTests=iaf` in the checkout.

## Porting notes

The reference is [Ice and Fire for Forge 1.20.1](https://modrinth.com/mod/ice-and-fire-dragons/version/EzN8KQYF).
The client reads the pinned model constructors as data and builds Salamander model parts.
Animation and steering are implemented for 1.7.10.

* Not included: Sirens, Cyclopes, Death Worms, Gorgons, the Dread Queen, the bestiary and the lectern.
  1.7.10 has no banners, so there are no banner patterns.
* Vanilla 1.7.10 lacks Luck and Unluck, so one Pixie color uses Night Vision and Blindness.
  Ambrosia gives no Luck.
* Levitation is upward motion with sparks, without an icon. There are no shields for the Macuahuitl to disable.
* Copper ore drops itself. Frost Stew uses quartz and Lightning Stew a gold ingot.
* The Scribe has no job site. He learns new trades as other 1.7.10 villagers do.
* Vanilla villages only generate in plains, deserts and savannas, so the taiga and snowy Scribe houses
  need a mod that adds village biomes.

## For mod developers

Two events on Forge's bus can be canceled:

* `api.GriefEvent` before a dragon, Troll, Sea Serpent or Myrmex changes a block.
* `api.DragonBreathEvent` where a dragon's breath lands.
