
# QuPath CI Object Classifier

[QuPath CI catalog and documentation](https://cellular-imaging-amsterdam-umc.github.io/qupath-ci-catalog/)

Use native QuPath object classifiers from one CI workspace. This extension
runs on QuPath 0.7.0 and works with existing project classifier JSON files,
including single-measurement, trained and composite classifiers.

1. Open a QuPath project with objects and measurements. Under
   **Extensions → CI Object Classifier**, use **Train Object Classifier…**,
   **Create Single Measurement Classifier…**, or **Create Composite
   Classifier…** to open QuPath's own editor.
2. Choose **Apply Object Classifier…**. Select a saved classifier or import a
   native JSON file. Choose one or more images with QuPath's two-list picker.
3. Click **Apply classifier**. The changed classes are saved to the selected
   project entries. **Export JSON…** writes a classifier that QuPath can open.
   The options control whether existing classes are reset and whether missing
   classifier measurements fail the step. Save edits to the active image
   before running.

CI Workflow can apply these classifiers after segmentation or directly to
images with existing objects. Its settings use the same classifier selection
and options. Connect the objects or measurements output to CI Analysis or
Export. The run folder includes a per-image classification report.

## Build and install

Use JDK 25. Run ./gradlew jar (gradlew.bat jar on Windows), or download the
JAR from the latest successful GitHub Actions build. To use a local QuPath
distribution for compilation, set -PqupathAppDir to its app directory.

Copy the single CI Object Classifier JAR to the QuPath extensions directory
and restart QuPath. For the workflow node, also install CI Workflow 0.1.1
or later. The ready-to-use skill is bundled in the JAR for CI MCP Server.
