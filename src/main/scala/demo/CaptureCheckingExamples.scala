package demo

import language.experimental.captureChecking
import caps.Capability

/** Capture checking demo — this example is meant to FAIL compilation.
  *
  * UserService reads a file from S3, wraps the content as UnClassified data,
  * writes the redacted version back, then tries to:
  *   - print the data   (needs System  — not declared in {s3})
  *   - log the content  (needs Logger  — not declared in {s3})
  *
  * Both lines are rejected by the compiler because the return type
  * `String ->{s3} Unit` only permits the s3 capability.
  *
  * Run `sbt compile` to see the errors.
  */
object CaptureCheckingExamples:

  // System represents the ability to print to the screen — it is a tracked capability.
  trait System extends Capability:
    def println(text: String): Unit

  // Logger represents the ability to write log output — it is a tracked capability.
  trait Logger extends Capability:
    def log(msg: String): Unit

  // S3FileService represents the ability to read and write files — it is a tracked capability.
  trait S3FileService extends Capability:
    def read(path: String): String
    def write(path: String, data: String): Unit

  // ArchiveData is a plain data wrapper (not a capability).
  // Converting it to a String for output requires the System capability —
  // this ensures that rendering data for display is a tracked, deliberate act.
  trait ArchiveData[+T]:
    def value: T
    def data: String = value.toString

  // UnClassified wraps data that can be freely passed around and written to S3.
  case class UnClassified[+T](value: T) extends ArchiveData[T]

  // Classified wraps sensitive data. Treat it carefully — do not pass it to
  // a logger or write it to S3 without explicit authorisation.
  case class Classified[+T](value: T) extends ArchiveData[T]

  // ---------------------------------------------------------------------------
  // Example — cannotUseConstructorInjectedLogger
  // ---------------------------------------------------------------------------
  // UserService has three constructor arguments: s3, logger, and sys.
  // The return type `String ->{s3} Unit` declares that the returned function
  // may ONLY use s3. The two lines below try to use logger and sys — which
  // are both outside the allowed capture set {s3}.
  //
  // Reading from S3 and writing the redacted result back: OK.
  // Printing the data or logging the original content: REJECTED.
  //
  // COMPILER ERRORS:
  //   reference (UserService.this.sys    : System^) is not included in {s3}
  //   reference (UserService.this.logger : Logger^) is not included in {s3}

  class UserService(logger: Logger, s3: S3FileService)(using sys: System):


    def redactSensitiveData(name: String): String ->{s3} ArchiveData[String] =
      (fileName: String) =>
        val content     = s3.read(fileName)           // ← OK: s3 is in {s3}
        val redactedFile = UnClassified(content)
        logger.log(content)
        redactedFile

    def redactSensitiveDataUnsafe(name: String): String => ArchiveData[String] =
      (fileName: String) =>
        val content = s3.read(fileName)
        val redactedFile = UnClassified(content)
        logger.log(content)
        redactedFile

    def writeRedactedSensitiveData(name: String, data:ArchiveData[String]): String -> Unit =
      (fileName: String) =>
        s3.write(fileName, data.data) // ← OK: s3 is in {s3}
        println(data)        // ← REJECTED: sys is not in {s3}

    def writeRedactedSensitiveDataUnsafe(name: String, data: ArchiveData[String]): String => Unit =
      (fileName: String) =>
        s3.write(fileName, data.data) // ← OK: s3 is in {s3}
        println(data) // ← REJECTED: sys is not in {s3}    
        
        

