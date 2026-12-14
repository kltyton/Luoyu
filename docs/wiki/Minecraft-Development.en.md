# Minecraft Development: installation and project creation

[中文](Minecraft-Development.zh-CN.md) · [Wiki](Home.en.md)

This guide targets IntelliJ IDEA 2026.3.0.1 (build 263.7307.353), Minecraft Development 2026.3-1.9.1 and KltytonTemple 1.6.1. The current ZIP supports IDEA build 262 and later without an artificial upper cap; rebuild the extension only if a future IDEA release introduces breaking API changes.

KltytonTemple adds to Minecraft Development. Its existing Forge, Fabric, NeoForge, MultiLoader and Architectury templates remain available.

## 1. Prepare

Install and enable Minecraft Development and Gradle support. Register JDK 21 in IDEA; Minecraft 26.x targets also need JDK 25. Download the KltytonTemple repository. “Template directory” below means that checkout, not the new mod's destination.

The extension source is in `integrations/idea-plugin`. Its build creates:

```text
integrations/idea-plugin/build/distributions/KltytonTemple-IDEA-1.6.1.zip
```

To build it yourself, use the template's Java 25 Wrapper and specify the IDEA installation and Minecraft Development plugin directories:

```sh
./targets/neoforge-26.1.2/gradlew -p integrations/idea-plugin buildPlugin \
  -PideaHome=<IDEA installation> \
  -PminecraftDevHome=<Minecraft Development plugin directory>
```

On Windows, use that directory's `gradlew.bat`. This builds the extension, not a game target.

## 2. Install the extension

1. Open IDEA Settings.
2. Select Plugins, then Installed.
3. Open the gear menu beside the tabs and choose Install Plugin from Disk.
4. Select `KltytonTemple-IDEA-1.6.1.zip` itself. Do not extract it or select Minecraft Development's JAR.
5. Apply the change. If IDEA explicitly requires a restart, save current work before restarting.
6. Search Installed for KltytonTemple and confirm it is enabled.

Minecraft Development is a required dependency. Install or enable it before enabling KltytonTemple.

## 3. Add the template repository

The extension supplies target selection and linking. A template repository supplies the generated files.

1. Search Settings for Minecraft Development and open its page.
2. Locate Project Template Repositories in the project-creation section.
3. Use the list's + action to add a repository.
4. Name it KltytonTemple and select the Local provider.
5. Select `integrations/minecraft-development/templates` inside the template checkout.
6. Apply. Keep the Built In repository.

The selected directory must contain `.mcdev.template.json` and `assets`. For a checkout at `D:/Projects/KltytonTemple`, use:

```text
D:/Projects/KltytonTemple/integrations/minecraft-development/templates
```

Do not select the checkout root, the assets subdirectory or the new mod's destination. If the same Local entry already exists, verify it instead of adding a duplicate.

## 4. Create a project

1. Open File → New → Project.
2. Select Minecraft in the left-hand list. Use the current wizard rather than Minecraft (Old Wizard).
3. Select the Mod group and KltytonTemple template.
4. Fill in project name and location. Keep the new project separate from the template checkout.
5. Fill in mod ID, display name, authors, description, license and build coordinates on the left. The description box wraps visually; enter a single line of text.
6. Use JDK 21 for the root Gradle control project. Target compiler and Gradle JDKs are maintained independently.

The wizard starts with equal left and right panes. Mod information, version choices, build coordinates and JDK are on the left; selected targets are on the right. Drag the divider to adjust their widths. Each pane scrolls independently, and resizing the window retains the adjusted divider position.

```mermaid
flowchart LR
    L["Left: mod information and version choices"] --> A["Add target"]
    A --> R["Right: target table"]
    R --> C["Create project"]
```

Gradle script language selects `Groovy (.gradle)` or `Kotlin DSL (.gradle.kts)`. It covers root builds, target builds, settings, buildSrc build scripts and shared conventions. KTS projects share the same common sources and build, run and publishing tasks.

The generated root and targets keep only the selected build/settings files. KTS projects do not retain parallel Groovy entries. Additional targets follow this choice through addTarget. The root gradle.properties records `temple_build_dsl`; changing this property alone does not rewrite an existing project's scripts.

Use lowercase letters, digits and underscores for mod IDs, such as `temple_demo`. Use your own Java namespace, such as `io.github.kltyton.templedemo`; retain no example group or template mod ID.

## 5. Select targets

Wait for the official version catalogs to load. Language offers Simplified Chinese and English; the target controls, table, status and messages follow this selection.

1. Choose Minecraft from its dropdown.
2. Choose an available Loader for that release.
3. Choose Loader version. Fabric also needs a Fabric API version. The number beside each label is the available choice count. Recommended labels identify defaults without removing historical releases.
4. The Minecraft Java requirement is displayed automatically.
5. Use Add target to put the combination into the table on the right. It remains disabled while compatible releases and Java metadata are loading.
6. For another Loader on the same Minecraft release, change Loader and add another row.
7. Repeat for additional releases. Each row represents one target.
8. Select a row and use Remove selected to remove it. Keep at least one target.
9. Choose the primary development combination from Default editing target above the table. This dropdown contains the added targets. Choosing neoforge-26.2 makes common use that Minecraft, NeoForge and Java environment on first import. Creation writes both the root default and the local selection record, without resetting them to the first row. Removing the default chooses the first remaining entry; another entry can be selected manually.

For Fabric and NeoForge on 1.21.1, add `1.21.1 + fabric`, then `1.21.1 + neoforge`. They become independent targets with matching dependency environments.

Refresh versions downloads the catalog again without rewriting rows already selected. Include preview versions controls beta, alpha and RC Loader/API choices without hiding historical releases. Minecraft choices cover official releases from 1.17 within the available build pipelines. Old and newer Forge generations use different pipelines. The nine baseline examples do not limit the dropdown list.

| Field | Source and filtering |
| --- | --- |
| Minecraft, Java | Mojang version manifest and per-release Java metadata |
| Fabric Loader | Fabric Meta `/v2/versions/loader/<minecraft>`, retaining compatible release history |
| Fabric API | Fabric's project on Modrinth, filtered by exact `game_versions` |
| Forge | Forge Maven metadata, grouped by Minecraft release |
| NeoForge | NeoForge Maven metadata, grouped by Minecraft release, with optional preview filtering |

These sources describe published releases. Blueprints generate build entries for the appropriate generation; existing game code still needs adaptation. A listed version has not necessarily passed this project's build. Download failures retain the HTTP/URL or exception in the error-detail tooltip, so the relevant service and IDEA proxy can be checked.

## 6. Import all Gradle targets

The extension selects JDKs using each target's `gradle_java_version`. A target with a missing JDK remains pending while other targets continue linking. Register the required version under Project Structure → SDKs to trigger another attempt. Changing the target's Java requirement also rechecks an existing selection.

Open the generated project and allow the root Gradle model to load. With `temple_idea_project=true`, the extension links every configured target as an independent Gradle project.

For an existing project, set `temple_idea_project=true` in the root `gradle.properties`. The extension watches both this marker and target configuration changes. Reopen the project after installing or updating the extension to load its current linking listener.

Use Sync All Gradle Projects. After completion, the root and all target projects should be present, with matching source modules and classpaths.

`select_<target>` selects the default target and the common editing SDK. Sync all Gradle projects after changing it; the common module then uses the selected Minecraft/Loader environment while all targets remain linked.

The extension also assigns other compat directories to suitable target common source-set modules. Shared main may use NeoForge 26.2 while Forge adapters use a suitable Forge SDK. Each directory has one source owner, updated with its module dependencies after synchronization. Sync Gradle after adding an adapter directory to include it in the source model. Existing projects need the common build and shared convention updates as well as the extension; installing the ZIP does not rewrite a mod project's build files.

For a “Source layout needs attention” notification, distinguish the categories:

| Message | Action |
| --- | --- |
| Missing or stale model | Sync all targets; older schemas must be exported again |
| Invalid model | Use the target name and error to inspect common root exports and project paths |
| Common module not imported | Resolve that target's Gradle import and JDK association |
| No target uses a path | Inspect common's actual selection predicates; repeated refreshes cannot assign an unsupported branch |
| Duplicate Java path in a target | Make adapter predicates exclusive so same-name implementations are not selected together |

Until all models and modules are ready, the extension retains the last complete source assignment to avoid a partial transfer across targets. `verifySourceLayout` prints the full issue list and target roots without synchronizing or building. Follow the [source directory rules](../dev/source-layout.en.md) for layer and responsibility classification.

Each target uses its own Wrapper and Gradle JDK. JDK 21 and JDK 25 targets can coexist; do not replace their configurations with one shared version.

## 7. Develop

See [README](../../README.en.md) for complete task and property mappings. The Gradle tool window and command line invoke the same tasks.

- Build: `build_<target>`.
- Inspect an existing release JAR: `verify_<target>`.
- Client, server and datagen: use the target tasks within the current acceptance scope.
- Add a target: `addTarget`, using the same selection table.
- Publish: platform tasks open a form and keep credentials in the publishing process.

Shared sources still need to match each Minecraft API.

The Gradle createProject form uses the same target table. Its license selector includes common choices and accepts other valid license identifiers. Browse selects the destination directory; specify a new directory name because the generator refuses existing directories. Plugin development sources and wizard assets stay in the template checkout instead of being copied into the generated mod project.

## 8. Troubleshooting

| Symptom | Check |
| --- | --- |
| KltytonTemple is missing from New Project | Extension enabled; Local path directly contains the descriptor |
| Unknown kltyton_targets property | Extension not loaded or mismatched version |
| Version download failed | Network, IDEA proxy and official repositories; Refresh versions |
| A Loader is absent | Official data and blueprint coverage for that release |
| Target already exists | Edit that target or choose another combination instead of overwriting it |
| Only root/buildSrc modules are visible | Marker, extension and linked targets; Sync All |
| One target fails to sync | First error for that target; JDK, Wrapper, repositories and dependencies |
| Generated target does not compile | Matching APIs and build plugins; creation is not cross-version acceptance |

Check actual target modules and their source classpaths after synchronization. Game startup and newly selected version combinations still need their own acceptance.
