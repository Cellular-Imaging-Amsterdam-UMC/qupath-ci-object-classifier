
package qupath.ext.ciobjects;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import javafx.application.Platform;
import javafx.stage.Window;
import qupath.lib.classifiers.object.ObjectClassifier;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.images.ImageData;
import qupath.lib.plugins.workflow.DefaultScriptableWorkflowStep;
import qupath.lib.projects.Project;
import qupath.lib.projects.ProjectImageEntry;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.FutureTask;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

public final class WorkflowObjects {
    private static final Gson JSON = new Gson();
    record Settings(String classifier, boolean resetExisting, boolean requireMeasurements) {}

    public static JsonObject configure(QuPathGUI gui, Window owner, ImageData<BufferedImage> image, JsonObject config) throws Exception {
        var settings = ObjectClassifierWindow.configure(gui, owner, config.isEmpty() ? null : JSON.fromJson(config, Settings.class));
        return settings == null ? null : JSON.toJsonTree(settings).getAsJsonObject();
    }

    public static List<ProjectImageEntry<BufferedImage>> run(QuPathGUI gui, Project<BufferedImage> project,
            List<ProjectImageEntry<BufferedImage>> images, JsonObject config, Path folder,
            BooleanSupplier cancelled, BiConsumer<Double, String> progress) throws Exception {
        var settings = JSON.fromJson(config, Settings.class);
        var records = apply(gui, project, images, settings, cancelled, progress);
        Files.writeString(folder.resolve("classification.json"), JSON.toJson(records));
        return images;
    }

    static List<Map<String, Object>> apply(QuPathGUI gui, Project<BufferedImage> project, List<ProjectImageEntry<BufferedImage>> images,
            Settings settings, BooleanSupplier cancelled, BiConsumer<Double, String> progress) throws Exception {
        if (settings == null || settings.classifier() == null
                || !project.getObjectClassifiers().getNames().contains(settings.classifier()))
            throw new IllegalArgumentException("Select a saved QuPath project object classifier.");
        ObjectClassifier<BufferedImage> classifier = project.getObjectClassifiers().get(settings.classifier());
        var records = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < images.size(); i++) {
            check(cancelled);
            var entry = images.get(i);
            progress.accept((double)i / images.size(), entry.getImageName() + " · Classifying objects");
            var data = entry.readImageData();
            try (var server = data.getServer()) {
                var objects = classifier.getCompatibleObjects(data);
                if (objects.isEmpty())
                    throw new IllegalArgumentException(entry.getImageName() + " · No objects are compatible with this classifier.");
                var missing = classifier.getMissingFeatures(data, objects);
                if (settings.requireMeasurements() && !missing.isEmpty()) {
                    var names = missing.entrySet().stream().limit(8)
                            .map(feature -> feature.getKey() + " (" + feature.getValue() + " objects)").toList();
                    throw new IllegalArgumentException(entry.getImageName() + " · Missing measurements: " + String.join(", ", names));
                }
                int changed = classifier.classifyObjects(data, objects, settings.resetExisting());
                var name = JSON.toJson(settings.classifier());
                if (settings.resetExisting())
                    data.getHistoryWorkflow().addStep(new DefaultScriptableWorkflowStep("Run object classifier",
                            Map.of("Classifier", settings.classifier()), "runObjectClassifier(" + name + ")"));
                var save = new FutureTask<>(() -> {
                    check(cancelled);
                    if (gui != null && gui.getProject() != project) throw new IllegalStateException("The active project changed.");
                    var active = gui == null ? null : gui.getImageData();
                    boolean shown = active != null && entry.equals(project.getEntry(active));
                    if (shown && active.isChanged())
                        throw new IllegalStateException("Save the active image before classifying its objects.");
                    entry.saveImageData(data);
                    if (shown) {
                        active.getHierarchy().setHierarchy(data.getHierarchy());
                        active.getHistoryWorkflow().addSteps(data.getHistoryWorkflow().getSteps().stream()
                                .skip(active.getHistoryWorkflow().getSteps().size()).toList());
                        active.setChanged(false);
                    }
                    return null;
                });
                if (gui == null) save.run(); else Platform.runLater(save);
                save.get();
                records.add(Map.of("imageId", entry.getID(), "image", entry.getImageName(), "compatibleObjects", objects.size(),
                        "changedClasses", changed, "missingFeatures", missing));
                progress.accept((i + 1.0) / images.size(), entry.getImageName() + " · " + changed + " classifications changed");
            }
        }
        return records;
    }

    private static void check(BooleanSupplier cancelled) {
        if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) throw new CancellationException("Classification stopped.");
    }

    private WorkflowObjects() {}
}
