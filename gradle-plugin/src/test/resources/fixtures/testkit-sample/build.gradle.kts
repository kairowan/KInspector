plugins {
    id("io.github.kariowan.kinspector")
}

kInspector {
    formats.set(listOf("terminal", "json", "html", "markdown", "sarif"))
    outputDir.set(layout.buildDirectory.dir("reports/kinspector"))
    sarifCategory.set("testkit-sample")
}
