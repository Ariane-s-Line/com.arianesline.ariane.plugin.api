# Opening an aggregation

An editor that supports aggregation loading calls `DataServerPlugin.setAggregationLoader` before showing the plugin UI. Retain the supplied loader for that editor and enable aggregation actions once the callback arrives. Ariane 26.6.0 requires host wiring to supply it.

## Plugin usage

To open an existing file in the current editor, pass its path. The loader reads the definition in the background and resolves member names relative to the file's parent.

```java
CompletionStage<CaveSurveyInterface> displayed = loader.load(Path.of("/surveys/system.agr"));
```

To open a selection directly, supply the folder containing the member files and their names relative to it. No AGR file is created. For example, given two downloaded projects and the unit name used by the survey:

```java
var document = new AggregationDocument("North and South", unitName, List.of(
    new AggregationDocument.Member(":north.tml", AggregationMemberType.TML),
    new AggregationDocument.Member(":caves:south.tml", AggregationMemberType.TML)
), List.of());

CompletionStage<CaveSurveyInterface> displayed = loader.load(document, downloadDirectory);
```

Both stages finish when the host finishes displaying the merged survey. Use `survey.getAggregation()` to inspect individual member errors and station provenance. Handle exceptional completion for a failed open. Dispatch any JavaFX UI updates to the application thread.

## Editor implementation

Supply a background executor and an adapter for the editor's current-window aggregation operation:

```java
var loader = new AggregationLoader(backgroundExecutor, (document, memberRoot, sourceFile) ->
    editor.openAggregation(document, memberRoot, sourceFile));
plugin.setAggregationLoader(loader);
```

Here `editor.openAggregation` is the operation the editor developer implements. It receives an immutable document, an absolute member root, and an optional source path. Build the native aggregation from the ordered members and closures. Resolve each stored name with `AggregationPaths.resolve(memberRoot, member.name())`. Retain the stored names for closure endpoints and station provenance. The object overload needs no generated file, save step, or backing filename.

Perform member I/O and merging on a worker. Apply the result to the current editor on the FX thread and complete the returned stage with the displayed survey. Report a failed member through its result metadata. Complete the stage exceptionally when the open as a whole fails. For an object-originated load, the runtime aggregation returns the document name, the supplied root, an empty source-file optional, and null from the legacy file getter.

For editor acceptance, open two known surveys with overlapping local station IDs through the object overload. Check that both appear together in the same window, that each merged station maps to its original member and ID, and that the member directory still contains only the input files. Open an equivalent native AGR and check the same display and provenance, with its source path present.
