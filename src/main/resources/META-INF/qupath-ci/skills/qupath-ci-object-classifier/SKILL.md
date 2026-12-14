---
name: qupath-ci-object-classifier
description: Apply a saved native QuPath object classifier to project annotations or detections.
---

# CI Object Classifier

The classifier is a native QuPath project resource. Use the exact name of an
installed project classifier. QuPath's own editors train, create threshold
classifiers and combine classifiers into native JSON. Existing JSON can be
imported through the CI Object Classifier window.

In CI Workflow, use the OBJECT_CLASSIFIER step. Properties are classifier
(project classifier name), resetExisting (boolean), and requireMeasurements
(boolean). When requireMeasurements is true, any missing required feature
stops the step with the image and feature names. The step updates the
classification of already existing compatible objects in the project entry.
Input may be IMAGES, OBJECTS or MEASUREMENTS. Output ports are OBJECTS and
MEASUREMENTS. The step writes classification.json with per-image counts.
Connect it to CI Analysis or Export with the corresponding port.

## Reference

https://cellular-imaging-amsterdam-umc.github.io/qupath-ci-catalog/extensions.html#object-classifier

- OBJECT_CLASSIFIER (IMAGES, OBJECTS, MEASUREMENTS → OBJECTS, MEASUREMENTS) https://cellular-imaging-amsterdam-umc.github.io/qupath-ci-catalog/workflow.html#step-object-classifier
