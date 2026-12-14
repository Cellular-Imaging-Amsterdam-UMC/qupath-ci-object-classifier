
package qupath.ext.ciobjects;

import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.SnapshotParameters;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;
import qupath.lib.classifiers.object.ObjectClassifiers;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.gui.dialogs.Dialogs;
import qupath.lib.projects.Project;
import qupath.lib.projects.ProjectImageEntry;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;

final class ObjectClassifierWindow {
    private static final String TITLE = CIObjectClassifierExtension.TITLE;
    private final QuPathGUI gui;
    private final Stage stage = new Stage();

    ObjectClassifierWindow(QuPathGUI gui) {
        this.gui = gui;
        stage.initOwner(gui.getStage());
        stage.setTitle(TITLE);
        style(stage);
    }

    void show() {
        if (stage.isShowing()) {
            stage.toFront();
            return;
        }
        var project = gui.getProject();
        if (project == null) {
            Dialogs.showErrorMessage(TITLE, "Open a QuPath project.");
            return;
        }
        try { build(project); }
        catch (IOException error) { Dialogs.showErrorMessage(TITLE, error); return; }
        stage.show();
    }

    private void build(Project<BufferedImage> project) throws IOException {
        var form = new Form(project, stage, null);
        var images = new javafx.beans.property.SimpleObjectProperty<List<ProjectImageEntry<BufferedImage>>>(List.of());
        if (gui.getImageData() != null) {
            var current = project.getEntry(gui.getImageData());
            if (current != null) images.set(List.of(current));
        }
        var choose = CiUi.button("Choose images…");
        var count = new Label();
        count.textProperty().bind(javafx.beans.binding.Bindings.createStringBinding(
                () -> images.get().size() + " selected", images));
        choose.setOnAction(e -> CiUi.chooseImages(gui, stage, project.getImageList(), images.get(), "Object Classifier images",
                "Move images to the right-hand list to classify their existing objects.").ifPresent(images::set));
        var heading = new Label(TITLE, CIObjectClassifierExtension.icon(30));
        heading.setStyle("-fx-font-size: 1.5em; -fx-font-weight: bold;");
        var status = new Label("Select a classifier and the images you want to process.");
        status.setWrapText(true);
        status.setMinHeight(42);
        var progress = new ProgressBar(0);
        progress.setMaxWidth(Double.MAX_VALUE);
        var run = CiUi.button("Apply classifier");
        run.setDefaultButton(true);
        var stop = CiUi.button("Stop");
        stop.setDisable(true);
        var busy = new javafx.beans.property.SimpleBooleanProperty();
        run.disableProperty().bind(busy.or(form.classifiers.valueProperty().isNull()).or(
                javafx.beans.binding.Bindings.createBooleanBinding(() -> images.get().isEmpty(), images)));
        choose.disableProperty().bind(busy);
        form.body.disableProperty().bind(busy);
        var footer = new HBox(8, stop, run);
        footer.setAlignment(Pos.CENTER_RIGHT);
        var body = new VBox(12, new HBox(10, heading, CiGuide.help()), new HBox(10, choose, count), form.body, new Separator(), status, progress, footer);
        body.setPadding(new Insets(16));
        stage.setScene(new Scene(body, 600, 380));
        stage.setOnCloseRequest(e -> { if (busy.get()) e.consume(); });
        run.setOnAction(e -> {
            if (gui.getProject() != project) {
                status.setText("The active project changed. Reopen the classifier window.");
                return;
            }
            if (gui.getImageData() != null && gui.getImageData().isChanged()
                    && images.get().contains(project.getEntry(gui.getImageData()))) {
                status.setText("Save the active image before classifying its objects.");
                return;
            }
            var selected = List.copyOf(images.get());
            var settings = form.settings();
            var cancelled = new java.util.concurrent.atomic.AtomicBoolean();
            var task = new Task<Void>() {
                @Override protected Void call() throws Exception {
                    WorkflowObjects.apply(gui, project, selected, settings, cancelled::get,
                            (fraction, detail) -> { updateProgress(fraction, 1.0); updateMessage(detail); });
                    return null;
                }
            };
            busy.set(true);
            stop.setDisable(false);
            stop.setOnAction(event -> { cancelled.set(true); stop.setDisable(true); });
            progress.progressProperty().bind(task.progressProperty());
            status.textProperty().bind(task.messageProperty());
            Runnable complete = () -> {
                progress.progressProperty().unbind();
                status.textProperty().unbind();
                busy.set(false);
                stop.setDisable(true);
                stop.setOnAction(null);
            };
            task.setOnSucceeded(event -> {
                complete.run();
                status.setText("Classification saved for " + selected.size() + " image(s).");
            });
            task.setOnFailed(event -> {
                complete.run();
                var error = task.getException();
                if (error instanceof java.util.concurrent.ExecutionException && error.getCause() != null)
                    error = error.getCause();
                status.setText(cancelled.get() ? "Classification stopped." : error.getMessage());
            });
            Thread.ofVirtual().name("ci-object-classifier").start(task);
        });
    }

    static WorkflowObjects.Settings configure(QuPathGUI gui, Window owner, WorkflowObjects.Settings old) throws IOException {
        var dialog = CiUi.<WorkflowObjects.Settings>dialog();
        dialog.initOwner(owner);
        dialog.initModality(Modality.NONE);
        dialog.setTitle(TITLE + " · Workflow settings");
        var form = new Form(gui.getProject(), owner, old);
        var accept = new ButtonType("Save step", ButtonBar.ButtonData.OK_DONE);
        var pane = dialog.getDialogPane();
        pane.setPrefWidth(525);
        pane.setContent(form.body);
        pane.getButtonTypes().setAll(ButtonType.CANCEL, accept);
        pane.lookupButton(accept).disableProperty().bind(form.classifiers.valueProperty().isNull());
        dialog.setOnShowing(event -> { if (pane.getScene().getWindow() instanceof Stage stage) style(stage); });
        dialog.setResultConverter(type -> type == accept ? form.settings() : null);
        return dialog.showAndWait().orElse(null);
    }

    private static void style(Stage stage) {
        var options = new SnapshotParameters();
        options.setFill(Color.TRANSPARENT);
        stage.getIcons().setAll(CIObjectClassifierExtension.icon(16).snapshot(options, null),
                CIObjectClassifierExtension.icon(32).snapshot(options, null));
    }

    private static final class Form {
        final ComboBox<String> classifiers = new ComboBox<>();
        final CheckBox reset = new CheckBox("Reset existing classifications before applying");
        final CheckBox require = new CheckBox("Require all classifier measurements");
        final VBox body;
        private final Project<BufferedImage> project;
        private final Window owner;

        Form(Project<BufferedImage> project, Window owner, WorkflowObjects.Settings old) throws IOException {
            this.project = project;
            this.owner = owner;
            classifiers.setId("ci-objects-classifier");
            classifiers.setPromptText("Select a saved project classifier");
            classifiers.setMaxWidth(Double.MAX_VALUE);
            classifiers.setVisibleRowCount(12);
            HBox.setHgrow(classifiers, Priority.ALWAYS);
            var importFile = CiUi.button("Import JSON…");
            importFile.setOnAction(e -> importJson());
            var exportFile = CiUi.button("Export JSON…");
            exportFile.disableProperty().bind(classifiers.valueProperty().isNull());
            exportFile.setOnAction(e -> exportJson());
            var reload = CiUi.button("Refresh");
            reload.setOnAction(e -> {
                try { reload(classifiers.getValue()); }
                catch (IOException error) { Dialogs.showErrorMessage(TITLE, error); }
            });
            reset.setSelected(old == null || old.resetExisting());
            require.setSelected(old == null || old.requireMeasurements());
            var explanation = new Label("Use a classifier trained in QuPath, or import a native object-classifier JSON file.");
            explanation.setWrapText(true);
            explanation.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
            body = new VBox(9, new Label("Project object classifier"), new HBox(8, classifiers, reload),
                    new HBox(8, importFile, exportFile), reset, require, explanation);
            reload(old == null ? null : old.classifier());
        }

        WorkflowObjects.Settings settings() {
            return new WorkflowObjects.Settings(classifiers.getValue(), reset.isSelected(), require.isSelected());
        }

        private void reload(String name) throws IOException {
            classifiers.getItems().setAll(project.getObjectClassifiers().getNames().stream().sorted().toList());
            if (name != null && classifiers.getItems().contains(name)) classifiers.setValue(name);
            else if (classifiers.getItems().size() == 1) classifiers.getSelectionModel().selectFirst();
            else classifiers.getSelectionModel().clearSelection();
        }

        private void importJson() {
            var picker = chooser("Import QuPath object classifier");
            var file = picker.showOpenDialog(owner);
            if (file == null) return;
            var proposed = file.getName().replaceFirst("(?i)\\.json$", "");
            var dialog = new TextInputDialog(proposed);
            dialog.initOwner(owner);
            dialog.setTitle("Import QuPath object classifier");
            dialog.setHeaderText("Save this classifier to the project");
            dialog.setContentText("Classifier name");
            var result = dialog.showAndWait();
            if (result.isEmpty()) return;
            var name = result.get().strip();
            if (!name.matches("[\\p{L}\\p{N}_-][\\p{L}\\p{N}_ .-]{0,79}") || name.endsWith(".")) {
                Dialogs.showErrorMessage(TITLE, "Enter a classifier name without path separators.");
                return;
            }
            try {
                var resources = project.getObjectClassifiers();
                if (resources.contains(name) && !Dialogs.showConfirmDialog(TITLE, "Replace the classifier " + name + "?")) return;
                resources.put(name, ObjectClassifiers.readClassifier(file.toPath()));
                reload(name);
            } catch (Exception error) { Dialogs.showErrorMessage(TITLE, error); }
        }

        private void exportJson() {
            var name = classifiers.getValue();
            if (name == null) return;
            var picker = chooser("Export QuPath object classifier");
            picker.setInitialFileName(name + ".json");
            var file = picker.showSaveDialog(owner);
            if (file == null) return;
            try {
                ObjectClassifiers.writeClassifier(project.getObjectClassifiers().get(name), file.toPath());
            } catch (Exception error) { Dialogs.showErrorMessage(TITLE, error); }
        }

        private static FileChooser chooser(String title) {
            var picker = new FileChooser();
            picker.setTitle(title);
            picker.getExtensionFilters().add(new FileChooser.ExtensionFilter("QuPath object classifier (*.json)", "*.json"));
            return picker;
        }
    }
}
