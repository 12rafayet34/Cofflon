Cofflon 2.3 is the first release under this name. The framework underneath is the same ART hooking core; the manager that drives it has been rebuilt from the ground up for ColorOS 17.

> [!IMPORTANT]
> The manager keeps its package name and the module keeps its id, so an installed module stays where it is. A manager signed with the development key has to be uninstalled before this one: releases are signed with the project's own key from now on.

### 🎨 The manager, rebuilt
*   Every screen is drawn with the COUI kit: home with the framework state card and the log and about entries, the module list, per-app scopes, the module store, logs and their trace view, settings, system status, canary and the framework updater.
*   Material 3 is gone from the dependency tree. Progress, pull to refresh and prompts are drawn and animated by the app itself, from the same colour scheme as everything else.
*   The about screen answers which build this is: icon, version, build stamp and package name, links to the project and its licence, and the upstream projects this one stands on.
*   Detail pages slide in with the back gesture, and the bottom bar stays out of their way.

### 🔗 Links leave the app
*   Project, issue, licence and channel links now open in your own browser, so the page keeps its session and history. The manager no longer carries a second browser.

### 📦 Distribution
*   The module zip is named after the project: `Cofflon-v<version>-<build>-Release.zip`.
*   Release announcements and discussion are in the [Telegram channel](https://t.me/Cofflon).

---

*Please report what breaks, with the debug build that shows it.*
