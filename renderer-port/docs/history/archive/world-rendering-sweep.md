# World rendering sweep probes

## Initial line fallback comparisons

In the display-list hitbox baseline (`run-n05z66sr`), the exposed two-pixel gizmos differed at five positions
in sample 13. Two white pixels were missing, a corner stayed white where OpenGL drew red, and the blue view
vector extended by two pixels at its endpoint. The projected endpoint snapping experiment (`run-9knm4ctg`)
preserved all five mismatch locations. The experiment stayed in the local fixture.
Explicit diamond-exit fragment coverage reproduced the same hitbox and selection-outline differences
in the display-list controls `run-ga51t66z` and `run-sxuutvzx`. Those shaders also stayed in the fixtures.
The OpenGL line feedback probe (`run-lxep1xsi`) compared 500 endpoints with the matrices supplied to Vulkan.
The largest window-coordinate distance was below 0.00005 pixels. For the exposed blue view vector, applying
the endpoint test after offsetting the two copies predicts both extra pixels. Testing endpoint coverage on the
original center line first matches the blue pixels in the OpenGL capture.

The four-configuration fallback baselines all reported zero Vulkan validation errors.

| Pass | Exact populated frames | Remaining coverage differences |
| --- | ---: | --- |
| Selection outline, `run-ju62aj0k` | 45/79 | Two extra blends at the same corner in each affected frame. |
| Fishing, `run-2dxvnrsn` | 36/72 | Every one-pixel frame matched. Each of the 36 two-pixel frames differed on five pixels. |
| Entity gizmos, `run-2ztyg037` | 157/229 | All one-pixel and fully occluded frames matched. The exposed two-pixel phases differed on five pixels per clear frame and two per partially occluded frame. |
| F3 direction crosshair, `run-t6f5bppu` | 442/442 | None with the selection outline suppressed. |
