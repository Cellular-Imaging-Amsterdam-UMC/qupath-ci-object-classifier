
package qupath.ext.ciobjects;

import javafx.scene.canvas.Canvas;
import javafx.scene.control.MenuItem;
import javafx.scene.paint.Color;
import qupath.lib.common.Version;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.gui.extensions.QuPathExtension;
import qupath.process.gui.commands.CreateCompositeClassifierCommand;
import qupath.process.gui.commands.ObjectClassifierCommand;
import qupath.process.gui.commands.SingleMeasurementClassificationCommand;

public final class CIObjectClassifierExtension implements QuPathExtension {
    static final String TITLE = "CI Object Classifier";
    private ObjectClassifierWindow window;

    @Override public void installExtension(QuPathGUI gui) {
        var menu = gui.getMenu("Extensions>" + TITLE, true);
        var menuIcon = new javafx.scene.image.ImageView(new javafx.scene.image.Image(
                CIObjectClassifierExtension.class.getResourceAsStream("workflow-step.png")));
        menuIcon.setFitWidth(16);
        menuIcon.setFitHeight(16);
        menuIcon.setPreserveRatio(true);
        menu.setGraphic(menuIcon);
        menu.getItems().setAll(
                action("Apply Object Classifier…", () -> {
                    if (window == null) window = new ObjectClassifierWindow(gui);
                    window.show();
                }),
                action("Train Object Classifier…", new ObjectClassifierCommand(gui)),
                action("Create Single Measurement Classifier…", new SingleMeasurementClassificationCommand(gui)),
                action("Create Composite Classifier…", new CreateCompositeClassifierCommand(gui)));
        CiGuide.install(gui, menu);
    }

    @Override public String getName() { return TITLE; }
    @Override public String getDescription() { return "Train and apply native QuPath object classifiers to project images."; }
    @Override public Version getQuPathVersion() { return Version.parse("v0.7.0"); }

    private static MenuItem action(String name, Runnable command) {
        var item = CiUi.item(name);
        item.setOnAction(e -> command.run());
        return item;
    }

    static Canvas icon(int size) {
        var canvas = new Canvas(size, size);
        var g = canvas.getGraphicsContext2D();
        g.scale(size / 24.0, size / 24.0);
        g.setFill(Color.web("#176d64"));
        g.fillRoundRect(0, 0, 24, 24, 6, 6);
        g.setStroke(Color.web("#c7f5de"));
        g.setFill(Color.web("#c7f5de"));
        g.setLineWidth(1.6);
        g.strokeOval(5, 5, 6, 6);
        g.strokeRect(13, 5, 6, 6);
        g.strokePolygon(new double[]{5, 9, 13}, new double[]{19, 13, 19}, 3);
        g.fillOval(14, 14, 5, 5);
        return canvas;
    }
}
