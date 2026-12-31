# Contributing to BlueMap Sign Markers Extended

For a bug, describe what you expected and what happened. Include the versions of Paper, BlueMap and any optional plugins involved. For a feature request, explain what a player or server owner needs to do. Follow [Security](SECURITY.md) for private reports.

## Build and verify

Use the Gradle wrapper with JDK 25. Run `gradlew.bat clean build` on Windows or `sh gradlew clean build` on Linux and macOS. Install the JAR in `build/libs/` without the `-sources` suffix. See the [changelog](CHANGELOG.md) for the four-part version scheme.

Run `node --test src/test/js/labels.test.cjs` to verify the BlueMap sidebar labels.

To check the build in game, try both sides of a hanging sign. Cancel an edit, dye the sign and remove its support. Check the map after unloading the chunk, running `/bluemap reload` and restarting Paper. If you have multiple maps of the same world, check each map's render mask.

Run `/bmsignmarkers search` with a marker name and compare the results with BlueMap. Use `/bmsignmarkers list` as two players to check ownership and limits. If JourneyMap is installed, change `journey-map.categories` and reload. Check that excluded pins stay on BlueMap and that unrelated waypoints keep their visibility settings.

## Pull requests

1. Create a branch from `main`. Keep each change focused and add a regression test for changed behavior.
2. Run the build and relevant checks above. Describe what you tested, including any checks that still need a live server.
3. Explain how the change affects existing signs, markers and player-created layers. Document any migration steps.
4. Update the [player guide](docs/player-guide.md) or [server settings](docs/configuration.md) if behavior changes. The [marketplace listing](docs/listing.md) is a summary. Keep detailed instructions in the guides.

Keep logs, credentials, player data and server files out of commits. Contributions use the [MIT license](LICENSE).
