import mods.iceandfire.DragonForge;

DragonForge.removeRecipe("fire", <mobrewindiceandfire:dragonsteel_fire_ingot>);
DragonForge.addRecipe("fire", <minecraft:diamond>.withTag({forged: 1}) * 4, <ore:ingotGold> * 2, <minecraft:redstone> * 3, 10);
DragonForge.removeAll("ice");
DragonForge.addRecipe("lightning", <minecraft:emerald>, <minecraft:coal:1>, <minecraft:quartz>);
