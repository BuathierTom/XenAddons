# XenAddons v1.5.2

Minecraft `26.2` • `26.3` • Fabric • Java `25+`

## Added

- **Craft Cost** (MISC)
  - Shows `Craft Cost: <price>` in the tooltip of items that have something applied to them, right under the Bazaar or Lowest BIN line.
  - The base is the item's raw craft cost from the NEU recipes. Items without a recipe use their Bazaar or Lowest BIN price instead.
  - Everything applied to the item is added on top: reforge stone and apply cost, Recombobulator, stars and master stars, Hot and Fuming Potato Books, enchantments, gemstones and slot unlocks, ability and power scrolls, skins, dyes, runes, drill and rod parts, and more.
  - Kuudra armor (Crimson, Aurora, Terror, Fervor, Hollow) counts every prestige tier and the stars of every tier, priced in Crimson Essence, Kuudra Teeth, and Heavy Pearls.
  - Bazaar items are priced at their instant sell price.
  - Hovering an item in any inventory, including your own, shows a detail HUD with the base price and each upgrade. You can move it in the HUD editor.
  - "Hide HUD" turns the detail HUD off, "Hide HUD in Dungeons" hides it in dungeons (on by default), and "Hide from Tooltip" removes the tooltip line but keeps the HUD.
  - "Wardrobe Price" adds the value of each piece and the set total to the `Slot N` buttons of the Armor and Equipment Wardrobes.

## Fixed

- **Black items after `/xa`**
  - Opening `/xa` could turn your items into black squares until you opened a container. Items now stay normal.
- **`/xa` search bar on 26.3**
  - Typing in the search bar and text fields works again.

## Notes

- Craft Cost downloads the NotEnoughUpdates item repository from GitHub (about 9 MB) and refreshes it at most once a day.
- XenAddons is now built against Fabric Language Kotlin `1.14.2+kotlin.2.4.21`. Update it if you use an older version.
