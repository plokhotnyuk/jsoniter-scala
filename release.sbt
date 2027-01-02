import scala.sys.process.*
import sbtrelease.ReleaseStateTransformations.*

lazy val ensureJDK17: ReleaseStep = { st: State =>
  val javaVersion = System.getProperty("java.specification.version")
  if (javaVersion != "17") throw new IllegalStateException("Cancelling release, please use JDK 17")
  st
}

lazy val updateVersionInReadme: ReleaseStep = { st: State =>
  val extracted = Project.extract(st)
  val newVersion = extracted.get(version)
  val oldVersion = "git describe --abbrev=0".!!.trim.replaceAll("^v", "")

  def updateFile(path: String): Unit = {
    val oldContent = IO.read(file(path))
    val newContent = oldContent
      .replaceAll('"' + oldVersion + '"', '"' + newVersion + '"')
      .replaceAll('-' + oldVersion + '-', '-' + newVersion + '-')
      .replaceAll(':' + oldVersion + '"', ':' + newVersion + '"')
    IO.write(file(path), newContent)
    s"git add $path" !! st.log
  }

  updateFile("README.md")
  st
}

// Maven Central doesn't require checksums of signatures, but counts them in its monthly limit of published files
lazy val removeSignatureChecksums: ReleaseStep = { st: State =>
  val stagingDir = Project.extract(st).get(LocalRootProject / target) / "sona-staging"
  val files = (stagingDir ** ("*.asc.md5" || "*.asc.sha1")).get
  IO.delete(files)
  st.log.info(s"Removed ${files.size} checksums of signatures from $stagingDir")
  st
}

addCommandAlias(
  "releaseTest",
  "+jsoniter-scala-coreJVM/test; +jsoniter-scala-coreJS/test; +jsoniter-scala-coreWASM/test; +jsoniter-scala-coreNative/test; " +
  "+jsoniter-scala-decimal64JVM/test; +jsoniter-scala-decimal64JS/test; +jsoniter-scala-decimal64WASM/test; +jsoniter-scala-decimal64Native/test; " +
  "+jsoniter-scala-optJVM/test; +jsoniter-scala-optJS/test; +jsoniter-scala-optNative/test; " +
  "+jsoniter-scala-macrosJVM/test; +jsoniter-scala-macrosJS/test; +jsoniter-scala-macrosWASM/test; +jsoniter-scala-macrosNative/test; " +
  "+jsoniter-scala-circeJVM/test; +jsoniter-scala-circeJS/test; +jsoniter-scala-circeWASM/test; +jsoniter-scala-circeNative/test; "
)

addCommandAlias(
  "releaseMima",
  "+jsoniter-scala-coreJVM/mimaReportBinaryIssues; +jsoniter-scala-coreJS/mimaReportBinaryIssues; +jsoniter-scala-coreWASM/mimaReportBinaryIssues; +jsoniter-scala-coreNative/mimaReportBinaryIssues; " +
  "+jsoniter-scala-decimal64JVM/mimaReportBinaryIssues; +jsoniter-scala-decimal64JS/mimaReportBinaryIssues; +jsoniter-scala-decimal64WASM/mimaReportBinaryIssues; +jsoniter-scala-decimal64Native/mimaReportBinaryIssues; " +
  "+jsoniter-scala-optJVM/mimaReportBinaryIssues; +jsoniter-scala-optJS/mimaReportBinaryIssues; +jsoniter-scala-optNative/mimaReportBinaryIssues; " +
  "+jsoniter-scala-macrosJVM/mimaReportBinaryIssues; +jsoniter-scala-macrosJS/mimaReportBinaryIssues; +jsoniter-scala-macrosWASM/mimaReportBinaryIssues; +jsoniter-scala-macrosNative/mimaReportBinaryIssues; " +
  "+jsoniter-scala-circeJVM/mimaReportBinaryIssues; +jsoniter-scala-circeJS/mimaReportBinaryIssues; +jsoniter-scala-circeWASM/mimaReportBinaryIssues; +jsoniter-scala-circeNative/mimaReportBinaryIssues; "
)

addCommandAlias(
  "releasePublish",
  "+jsoniter-scala-coreJVM/publishSigned; +jsoniter-scala-coreJS/publishSigned; +jsoniter-scala-coreWASM/publishSigned; +jsoniter-scala-coreNative/publishSigned; " +
  "+jsoniter-scala-decimal64JVM/publishSigned; +jsoniter-scala-decimal64JS/publishSigned; +jsoniter-scala-decimal64WASM/publishSigned; +jsoniter-scala-decimal64Native/publishSigned; " +
  "+jsoniter-scala-optJVM/publishSigned; +jsoniter-scala-optJS/publishSigned; +jsoniter-scala-optNative/publishSigned; " +
  "+jsoniter-scala-macrosJVM/publishSigned; +jsoniter-scala-macrosJS/publishSigned; +jsoniter-scala-macrosWASM/publishSigned; +jsoniter-scala-macrosNative/publishSigned; " +
  "+jsoniter-scala-circeJVM/publishSigned; +jsoniter-scala-circeJS/publishSigned; +jsoniter-scala-circeWASM/publishSigned; +jsoniter-scala-circeNative/publishSigned; "
)

releaseCrossBuild := false

releaseProcess := Seq[ReleaseStep](
  ensureJDK17,
  checkSnapshotDependencies,
  inquireVersions,
  runClean,
  releaseStepCommandAndRemaining("releaseTest"),
  setReleaseVersion,
  releaseStepCommandAndRemaining("releaseMima"),
  updateVersionInReadme,
  commitReleaseVersion,
  tagRelease,
  releaseStepCommandAndRemaining("releasePublish"),
  removeSignatureChecksums,
  releaseStepCommand("sonaRelease"),
  setNextVersion,
  commitNextVersion,
  pushChanges
)

releaseVcsSign := true