package demo

import language.experimental.captureChecking
import caps.Capability

/** Capture checking demo — this file contains examples that FAIL compilation.
  *
  * Each failing method using `->` is paired with an identical unsafe method
  * using `=>` that compiles with no restrictions.
  *
  * Pair 1 — redactSensitiveData / redactSensitiveDataUnsafe
  *   Return type `String ->{s3} ArchiveData[String]` permits only s3.
  *   The logger call is rejected because logger is not in {s3}.
  *
  * Pair 2 — writeRedactedSensitiveData / writeRedactedSensitiveDataUnsafe
  *   Return type `String -> Unit` is completely pure — no capabilities allowed.
  *   The s3 write is rejected because s3 is not in the empty capture set {}.
  *
  * Run `sbt compile` to see the errors.
  */
object CaptureCheckingExamples:

  // Logger represents the ability to write log output — it is a tracked capability.
  trait Logger extends Capability:
    def log(msg: String): Unit

  // S3FileService represents the ability to read and write files.
  // It does not extend Capability itself — instead the ^ on the constructor
  // parameter tells the capture checker to treat that specific instance as a capability.
  trait S3FileService:
    def read(path: String): String
    def write(path: String, data: String): Unit

  // ArchiveData is a plain data wrapper (not a capability).
  trait ArchiveData[+T]:
    def value: T
    def data: String = value.toString

  // UnClassified wraps data that can be freely passed around and written to S3.
  case class UnClassified[+T](value: T) extends ArchiveData[T]

  // Classified wraps sensitive data. Treat it carefully — do not pass it to
  // a logger or write it to S3 without explicit authorisation.
  case class Classified[+T](value: T) extends ArchiveData[T]

  class UserService(logger: Logger, s3: S3FileService^):

    // ---------------------------------------------------------------------------
    // Pair 1 — redactSensitiveData
    // ---------------------------------------------------------------------------
    // Return type `String ->{s3} ArchiveData[String]` permits only s3.
    // Reading from S3 and wrapping the result: OK.
    // Logging the original content: REJECTED — logger is not in {s3}.
    //
    // COMPILER ERROR:
    //   reference (UserService.this.logger : Logger^) is not included in
    //   the allowed capture set {UserService.this.s3}

    // FAILS
    def redactSensitiveData(name: String): String ->{s3} ArchiveData[String] =
      (fileName: String) =>
        val content      = s3.read(fileName)      // ← OK: s3 is in {s3}
        val redactedFile = UnClassified(content)
        logger.log(content)                       // ← ERROR: logger is not in {s3}
        redactedFile

    // COMPILES — => places no restrictions
    def redactSensitiveDataUnsafe(name: String): String => ArchiveData[String] =
      (fileName: String) =>
        val content      = s3.read(fileName)
        val redactedFile = UnClassified(content)
        logger.log(content)                       // ← OK: => allows any capability
        redactedFile

    // ---------------------------------------------------------------------------
    // Pair 2 — writeRedactedSensitiveData
    // ---------------------------------------------------------------------------
    // Return type `String -> Unit` is completely pure — no braces means the
    // empty capture set {}: no capabilities are allowed at all.
    // Writing to S3: REJECTED — s3 is not in {}.
    //
    // COMPILER ERROR:
    //   reference (UserService.this.s3 : S3FileService^) is not included in
    //   the allowed capture set {}

    // FAILS
    def writeRedactedSensitiveData(name: String, data: ArchiveData[String]): String -> Unit =
      (fileName: String) =>
        s3.write(fileName, data.data)  // ← ERROR: s3 is not in {}
        println(data.data)             // ← OK: built-in println is not a tracked capability

    // COMPILES — => places no restrictions
    def writeRedactedSensitiveDataUnsafe(name: String, data: ArchiveData[String]): String => Unit =
      (fileName: String) =>
        s3.write(fileName, data.data)  // ← OK: => allows any capability
        println(data.data)



