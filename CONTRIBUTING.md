# Contributing to stomboard

Thank you for your interest in improving `stomboard`.

## Development Setup

1. Install JDK 25.
2. Clone the repository.
3. Build the project:

```bash
./gradlew build
```

On Windows PowerShell, use:

```powershell
.\gradlew.bat build
```

## Running the Local Test Server

Use the dedicated Gradle task to start the Minestom demo server:

```bash
./gradlew :testing:runTestServer
```

On Windows PowerShell:

```powershell
.\gradlew.bat :testing:runTestServer
```

Then connect with a 1.21.11-compatible client and use `/sidebar help` in-game.

## Coding Guidelines

- Use Kotlin style consistent with existing source files.
- Keep changes focused and minimal.
- Document non-obvious behavior with short, useful comments.
- Avoid introducing breaking API changes unless discussed first.

## Pull Request Process

1. Create a feature branch from `main`.
2. Make your changes with clear commit messages.
3. Run checks locally:

```bash
./gradlew build
```

4. Update documentation (`README.md` or docs site content) when behavior changes.
5. Open a pull request that includes:
   - A concise summary of what changed
   - Why the change is needed
   - Any testing steps and results

## Reporting Issues

When opening an issue, include:

- Expected behavior
- Actual behavior
- Reproduction steps
- Environment details (OS, Java version, Minestom version)

## Code of Conduct

Please be respectful and constructive in reviews and discussions.

