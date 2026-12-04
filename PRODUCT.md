# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Stack

Minecraft Forge 1.20.1 (`47.4.29`, Java 17) client/server addon mod bridging `rimulib-1.3.1-forge`, `the-shooting-star-demo-1.6.1-forge`, and `cinematic-0.18.30`.

## Users

Minecraft players operating *The Shooting Star* orbital weapons remotely from a stationary command station without traveling on foot to the strike zone.

## Product Purpose

Provide a tactile, first-person 3D orbital command console and live satellite camera workflow so operators can inspect remote terrain and moving entities, tune orbital weapon parameters, arm safety interlocks, trigger physical launch animations, and watch the authentic orbital strike cutscene from their base.

## Positioning

Remote-linked orbital strike terminal integrating Cinematic Interactions' diegetic first-person 3D workstation, real remote chunk/entity streaming (`SAT CAM` and console `3D LIVE` feed), and Rimulib's native `SaoUi`/`UiApi` WhiteSpace interface rather than a flat chest-style GUI screen.

## Operating Context

Seated in-world operator POV (`OrbitalConsoleStation`) and fullscreen optical satellite feed (`SatelliteCameraScreen`) inside Minecraft 1.20.1, driving three authentic cutscene phases (desk hand slam -> *The Shooting Star* orbital film -> impact pullback).

## Capabilities and Constraints

- Remote targeting (`X`, `Y/AUTO`, `Z`), 64×64 tactical radar map + remote `48×28×48` 3D live patch rendering, and fullscreen top-down `SAT CAM` entity tracking.
- Parameter tuning for all 6 *The Shooting Star* skills (`POWER`, `DAMAGE`, `SPEED`), Gravitia safety lock/confirm, waypoint & player radar targeting, and server-side strike authorization (`OrbitalConsoleBlockEntity`).
- Native Forge/Rimulib OpenGL shader & FBO rendering constraint: UI panels must render cleanly into offscreen `TextureTarget`s without breaking world picking or `LocalPlayer` chunk caching.

## Brand Commitments

Must embody *The Shooting Star*'s signature WhiteSpace (`SaoUi`) frosted pearl-glass visual language, `UiApi` vector typography, amber-gold selection highlights (`#F4B63F`), and official `64×32` skill artwork rather than Minecraft's default stone widgets or sharp colored boxes.

## Evidence on Hand

- Official `shooting_star_demo` skill banner sprites (`assets/shooting_star_demo/textures/gui/sprites/skill/stellar_remote/*.png`).
- Rimulib `SaoUi` core shader (`assets/rimulib/shaders/core/white_space.*`), `UiApi` (`DISPLAY`, `LABEL`, `MONO`) fonts, and `FilmApi` cutscene API.
- Cinematic Interactions `AddonMenuStation`, `Picking`, and `Scene` APIs.

## Product Principles

- Operate-mode precision and zero clutter: every pixel earns its place; avoid micro-buttons (`<`, `>`, `X`) and truncated pixel labels.
- Spatial honesty: the lower physical deck looks and behaves like machined hardware, while the upper 3-wing glass Hub displays live telemetry and clean `SaoUi` controls.
- Cross-surface consistency: both the 3D console Hub and fullscreen `SAT CAM` share the exact same `SaoUi` + `UiApi` vocabulary.
