# XenAddons v1.5.3

Minecraft `26.2` • `26.3` • Fabric • Java `25+`

## Fixed

- **Crash when opening `/xa` with Vulkan**
  - With Video Settings > Graphics API set to Vulkan, opening `/xa` closed the game instantly. The menu now opens and works with both OpenGL and Vulkan.
  - With Vulkan, the menu is rendered through a separate, hidden OpenGL context and then copied into the game. This keeps the frame rate up while `/xa` is open.
  - If that OpenGL context cannot be created on your system, `/xa` shows a chat message asking you to switch Graphics API to "Prefer OpenGL" instead of crashing.

## Notes

- Nothing changes for players using OpenGL, the default Graphics API.
- With Vulkan, the menu shows up one frame behind the game. You will not notice it in normal use.
