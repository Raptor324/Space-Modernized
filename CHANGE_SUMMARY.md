fix(sky): route additive sky quads through PackAdditiveQueue under shaders

- Replace `NtDirectPass` and custom `sky_tex_color`/`sky_color` gbuffer shaders in `CelestialEffects`, `SkyShader`, and `SkyShaders` with `HBM-Modernized`'s `PackAdditiveQueue.pushWithDepthMode(..., PackAdditiveQueue.DEPTH_MODE_SKY)` in `SkyTess.draw()`.
- Track `blendEnabled` and `blendDstRgb` in `SkyGL` so only additive textured sky draws (`blendEnabled && blendDstRgb == GL_ONE`) are queued for post-composite rendering with sky depth testing (`glDepthRange(1.0, 1.0)`).
- Keep `ShaderBindResync` cache/blend resynchronization in `CelestialEffects.renderSky()` and `SkyShader.stop()`.
- Keep 1.7.10 parity fixes in `CelestialSkyRenderer`, `LaytheSkyRenderer`, and `ThatmoSkyRenderer`.
