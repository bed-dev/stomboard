# Animations

## Animate Title

```kotlin
manager.animateTitle(
    player = player,
    frames = listOf("Lobby", "Queue", "Arena"),
    intervalMs = 500
)
```

## Animate One Line

```kotlin
manager.animateLine(
    player = player,
    lineIndex = 0,
    frames = listOf("Player: Steve", "Player: STEVE"),
    intervalMs = 250
)
```

## Animate Replacers

```kotlin
manager.animateReplacers(player, intervalMs = 1000) {
    mapOf(
        "{online}" to onlinePlayerCount().toString(),
        "{coins}" to getCoins(player).toString()
    )
}
```

## Stop Running Animations

```kotlin
manager.stopAnimations(player)
```

