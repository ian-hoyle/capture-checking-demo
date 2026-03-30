# Scala 3 Capture Checking Demo

A focused demo of Scala 3 capture checking, built around a realistic
`UserService` that reads files from S3 and handles sensitive data.

## The Key Idea in Plain English

Scala 3 lets you declare exactly which services a function is allowed to use,
directly in its type.

| Arrow | Meaning |
|---|---|
| `String -> Unit` | **Pure** — not allowed to use any capability |
| `String ->{s3} Unit` | May only use `s3` |
| `String ->{s3, logger} Unit` | May use `s3` and `logger` |
| `String => Unit` | **Unrestricted** — may use anything (the unsafe form) |

The compiler enforces the `->` form at every call site. The `=>` form places
no restrictions and always compiles.

## Project Structure

- **`CaptureCheckingExamples.scala`** — two methods using `->` that **fail** compilation,
  each paired with an identical method using `=>` that **compiles**
- **`CaptureCheckingFixed.scala`** — the matching safe versions

---

## Failing Pair 1 — `redactSensitiveData`

```scala
// FAILS — ->{s3} restricts the returned function to s3 only
def redactSensitiveData(name: String): String ->{s3} ArchiveData[String] =
  (fileName: String) =>
    val content      = s3.read(fileName)    // ✓ s3 is in {s3}
    val redactedFile = UnClassified(content)
    logger.log(content)                     // ✗ logger is not in {s3}
    redactedFile

// COMPILES — => places no restrictions
def redactSensitiveDataUnsafe(name: String): String => ArchiveData[String] =
  (fileName: String) =>
    val content      = s3.read(fileName)
    val redactedFile = UnClassified(content)
    logger.log(content)                     // ✓ anything is allowed
    redactedFile
```

**Compiler error on the `->` version:**
```
reference (UserService.this.logger : Logger^) is not included in the
allowed capture set {UserService.this.s3}
```

---

## Failing Pair 2 — `writeRedactedSensitiveData`

```scala
// FAILS — -> with no braces means completely pure: no capabilities allowed at all
def writeRedactedSensitiveData(name: String, data: ArchiveData[String]): String -> Unit =
  (fileName: String) =>
    s3.write(fileName, data.data)   // ✗ s3 is not in the empty capture set {}
    println(data)

// COMPILES — => places no restrictions
def writeRedactedSensitiveDataUnsafe(name: String, data: ArchiveData[String]): String => Unit =
  (fileName: String) =>
    s3.write(fileName, data.data)   // ✓ anything is allowed
    println(data)
```

**Compiler error on the `->` version:**
```
reference (UserService.this.s3 : S3FileService^) is not included in the
allowed capture set {}
```

---

## What about a completely global logger?

A global `object MyLogger extends Logger` (a Scala singleton) is a **stable path** —
the compiler does not treat it as a captured variable and will not reject it.
Capture checking only tracks capabilities that flow as constructor arguments or parameters.

The design principle that closes this gap is architectural:

> Capabilities should never be created globally. They must be created once
> at a trusted entry point and passed down explicitly as constructor arguments
> or parameters. The compiler then enforces every step from there.

---

## Build

```bash
sbt compile
```

Expected to **fail** with two errors, one from each `->` method.

## Requirements

- sbt 1.10+
- JDK 21+
- Scala 3.6.4 (downloaded automatically by sbt)

