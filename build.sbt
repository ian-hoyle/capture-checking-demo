lazy val root = project
  .in(file("."))
  .settings(
    name := "capture-checking-demo",
    version := "0.1.0",
    scalaVersion := "3.6.4",
    scalacOptions ++= Seq(
      "-experimental",
      "-language:experimental.captureChecking"
    )
  )

