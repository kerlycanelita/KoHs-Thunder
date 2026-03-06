# KoHs Thunder

## BETA 1.0 - IN ACTIVE DEVELOPMENT

KoHs Thunder is a Fabric client-side optimization mod focused on smoothing non-critical packet processing while keeping player actions responsive and legit.

This project is currently **BETA**:
- behavior can change between builds
- tuning values can be adjusted frequently
- not recommended for competitive production use without testing

## Target

- Minecraft: `1.21.10`
- Loader: Fabric Loader `0.18.4+`
- Java: `21`

## Main Features

- Adaptive deferred-task scheduler with priority lanes.
- Action-priority window to protect gameplay responsiveness (attack/use).
- Scoreboard packet coalescing to reduce cosmetic update spam.
- Dynamic sync profile based on latency, backlog and client/server tick pacing.
- Client command controls:
  - `/kohsnet on|off`
  - `/kohsnet net on|off`
  - `/kohsnet tps on|off`
  - `/kohsnet status`

## Build

```powershell
.\gradlew.bat clean build
```

Output jar:
- `build/libs/kohs-thunder-1.0.0.jar`

## Legitimacy

KoHs Thunder does not spoof packets or bypass server logic.
It only optimizes client-side handling of cosmetic/deferred work.
