buildscript {
  repositories {
    mavenCentral()
    maven("https://plugins.gradle.org/m2/")
    maven("https://repo.spring.io/plugins-release")
  }
}

plugins {
  id("org.jlleitschuh.gradle.ktlint") version "14.2.0"
  id("dev.detekt") version "2.0.0-alpha.2"
  id("org.springframework.boot") version "4.2.0"
  id("io.spring.dependency-management") version "1.1.7"
  id("com.google.devtools.ksp") version "2.3.14" apply false
  kotlin("jvm") version "2.4.21"
  kotlin("plugin.spring") version "2.4.21"
  kotlin("kapt") version "2.4.21"
  `maven-publish`
  signing
  jacoco
  application
}

val stagingDir = layout.buildDirectory.dir("staging-deploy")

tasks.register<Zip>("zipStagingRepository") {
  group = "publishing"
  description = "Creates a bundle zip for Maven Central upload"
  archiveFileName.set("bundle.zip")
  destinationDirectory.set(layout.buildDirectory.dir("distributions"))
  from(stagingDir)

  // Ensure all subproject publish tasks complete before zipping
  dependsOn(subprojects.mapNotNull { it.tasks.findByName("publishAllPublicationsToLocalStagingRepository") })
}

fun Project.isBomProject() = this.name.startsWith("zygarde-bom")

fun Project.isPublishingProject() = this.name.startsWith("zygarde")

allprojects {
  if (!isBomProject()) {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
      version.set("1.8.0")
    }
    // ktlint uses compiler internals from the Kotlin version it was built against.
    dependencies.add("ktlint", "org.jetbrains.kotlin:kotlin-compiler-embeddable:2.2.21")
  }

  repositories {
    mavenCentral()
    maven("https://jitpack.io")
  }
}

subprojects {
  version = rootProject.version

  if (isPublishingProject()) {
    apply(plugin = "org.gradle.maven-publish")
    apply(plugin = "org.gradle.signing")
    apply(plugin = "dev.detekt")
    dependencies {
      // The application BOM manages a newer compiler than detekt's analysis engine supports.
      add("detekt", "dev.detekt:detekt-cli:${detekt.toolVersion.get()}")
      add("detekt", "org.jetbrains.kotlin:kotlin-compiler:2.3.0")
    }

    publishing {
      repositories {
        maven {
          name = "LocalStaging"
          url = uri(rootProject.layout.buildDirectory.dir("staging-deploy"))
        }
      }
    }
  }

  if (isBomProject()) {
    apply(plugin = "java-platform")
    apply(plugin = "org.gradle.signing")
    publishing {
      publications {
        create<MavenPublication>("default") {
          groupId = "io.github.zygarde-projects"
          from(components["javaPlatform"])

          pom {
            name.set(project.name)
            description.set("Zygarde BOM - Bill of Materials for Zygarde framework")
            url.set("https://github.com/zygarde-projects/zygarde")

            licenses {
              license {
                name.set("MIT License")
                url.set("https://opensource.org/licenses/MIT")
              }
            }

            developers {
              developer {
                id.set("puni")
                name.set("puni")
                url.set("https://github.com/puni")
              }
            }

            scm {
              url.set("https://github.com/zygarde-projects/zygarde")
              connection.set("scm:git:git://github.com/zygarde-projects/zygarde.git")
              developerConnection.set("scm:git:ssh://git@github.com/zygarde-projects/zygarde.git")
            }
          }
        }
      }
    }
    signing {
      val signingKey = System.getenv("GPG_SIGNING_KEY")
      val signingPassword = System.getenv("GPG_SIGNING_PASSWORD") ?: ""
      if (!signingKey.isNullOrBlank()) {
        useInMemoryPgpKeys(signingKey, signingPassword)
        sign(publishing.publications["default"])
      }
    }
    return@subprojects
  }

  apply(plugin = "io.spring.dependency-management")
  apply(plugin = "kotlin")
  apply(plugin = "kotlin-kapt")
  apply(plugin = "org.jetbrains.kotlin.jvm")
  apply(plugin = "org.gradle.jacoco")

  configure<io.spring.gradle.dependencymanagement.dsl.DependencyManagementExtension> {
    imports {
      mavenBom("org.springframework.cloud:spring-cloud-dependencies:2026.0.0")
    }
  }

  configure<JavaPluginExtension> {
    toolchain {
      languageVersion.set(JavaLanguageVersion.of(25))
    }
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
  }

  tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
    compilerOptions {
      jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_25)
    }
  }

  dependencies {
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testImplementation("io.kotest:kotest-assertions-shared-jvm:5.9.1")
    testImplementation("io.kotest:kotest-assertions-core-jvm:5.9.1")
    testImplementation("io.mockk:mockk:1.13.17")
  }

  configurations.all {
    resolutionStrategy {
      eachDependency {
        when (requested.module.name) {
          "kotlinx-coroutines-core" -> useVersion("1.8.0")
          "kotlinx-coroutines-jdk8" -> useVersion("1.8.0")
        }
      }
    }
    exclude(group = "junit")
    exclude(group = "org.junit.vintage", module = "junit-vintage-engine")
  }

  task("housekeeping", Delete::class) {
    delete(file("out"))
  }

  tasks.getByName("clean").finalizedBy("housekeeping")
  tasks.getByName("test").finalizedBy("jacocoTestReport")

  tasks.withType<Test> {
    useJUnitPlatform()
    jvmArgs(
      "--add-opens=jdk.compiler/com.sun.tools.javac.api=ALL-UNNAMED",
      "--add-opens=jdk.compiler/com.sun.tools.javac.code=ALL-UNNAMED",
      "--add-opens=jdk.compiler/com.sun.tools.javac.comp=ALL-UNNAMED",
      "--add-opens=jdk.compiler/com.sun.tools.javac.file=ALL-UNNAMED",
      "--add-opens=jdk.compiler/com.sun.tools.javac.jvm=ALL-UNNAMED",
      "--add-opens=jdk.compiler/com.sun.tools.javac.main=ALL-UNNAMED",
      "--add-opens=jdk.compiler/com.sun.tools.javac.parser=ALL-UNNAMED",
      "--add-opens=jdk.compiler/com.sun.tools.javac.processing=ALL-UNNAMED",
      "--add-opens=jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED",
      "--add-opens=jdk.compiler/com.sun.tools.javac.util=ALL-UNNAMED"
    )
  }

  jacoco {
    toolVersion = "0.8.14"
  }

  tasks.withType<JacocoReport> {
    reports {
      html.required.set(true)
      xml.required.set(true)
      csv.required.set(false)
    }
  }

  tasks.jar {
    archiveClassifier.set("")
  }

  if (isPublishingProject()) {
    val sourceJar by tasks.creating(Jar::class) {
      group = JavaBasePlugin.DOCUMENTATION_GROUP
      description = "Source"
      archiveClassifier.set("sources")
      from(sourceSets.getByName("main").allSource)
    }

    val javadocJar by tasks.creating(Jar::class) {
      group = JavaBasePlugin.DOCUMENTATION_GROUP
      description = "Javadoc"
      archiveClassifier.set("javadoc")
      from(tasks.named("javadoc"))
    }

    tasks.detekt {
      setSource(files())
      dependsOn("detektMain")
    }

    tasks.named("check") {
      dependsOn("detektMain")
    }

    val checkModulePackages = tasks.register("checkModulePackages") {
      group = LifecycleBasePlugin.VERIFICATION_GROUP
      description = "Verifies that all main Kotlin sources in publishable modules use the zygarde.* package namespace"
      val mainSrcDir = file("src/main/kotlin")
      doLast {
        if (!mainSrcDir.exists()) return@doLast
        val violations = mainSrcDir.walkTopDown()
          .filter { it.isFile && it.extension == "kt" }
          .mapNotNull { ktFile ->
            val pkgLine = ktFile.useLines { lines ->
              lines.map { it.trim() }.firstOrNull { it.startsWith("package ") }
            }
            val pkg = pkgLine?.removePrefix("package ")?.trim()?.removeSuffix(";")
            if (pkg == null || (pkg != "zygarde" && !pkg.startsWith("zygarde."))) {
              "${ktFile.relativeTo(rootDir)}: expected package zygarde.* but found '${pkg ?: "<default>"}'"
            } else {
              null
            }
          }
          .toList()
        if (violations.isNotEmpty()) {
          throw GradleException("Package namespace violations in ${project.path}:\n" + violations.joinToString("\n"))
        }
      }
    }

    tasks.named("check") {
      dependsOn(checkModulePackages)
    }

    publishing {
      publications {
        create<MavenPublication>("default") {
          groupId = "io.github.zygarde-projects"
          from(components["java"])
          artifact(sourceJar)
          artifact(javadocJar)

          pom {
            name.set(project.name)
            description.set("Zygarde - A Kotlin framework for simplifying enterprise application development")
            url.set("https://github.com/zygarde-projects/zygarde")

            licenses {
              license {
                name.set("MIT License")
                url.set("https://opensource.org/licenses/MIT")
              }
            }

            developers {
              developer {
                id.set("puni")
                name.set("puni")
                url.set("https://github.com/puni")
              }
            }

            scm {
              url.set("https://github.com/zygarde-projects/zygarde")
              connection.set("scm:git:git://github.com/zygarde-projects/zygarde.git")
              developerConnection.set("scm:git:ssh://git@github.com/zygarde-projects/zygarde.git")
            }
          }

          // XXX merge dependencyMangement in generated pom.xml
          // https://github.com/spring-gradle-plugins/dependency-management-plugin/issues/257
          pom.withXml {
            val root = asNode()
            val nodes = root["dependencyManagement"] as groovy.util.NodeList
            if (nodes.size > 1) {
              val lastDependencyManagement = nodes.last() as groovy.util.Node
              val lastNodeDependencies = (lastDependencyManagement.get("dependencies") as groovy.util.NodeList).get(0) as groovy.util.Node
              nodes.take(nodes.size - 1).forEach { n ->
                if (n is groovy.util.Node) {
                  val dependencies = (n.get("dependencies") as groovy.util.NodeList).getAt("dependency")
                  dependencies.forEach { d ->
                    val dNode = d as groovy.util.Node
                    lastNodeDependencies.append(dNode)
                  }
                  root.remove(n)
                }
              }
            }
          }
        }
      }
    }

    signing {
      val signingKey = System.getenv("GPG_SIGNING_KEY")
      val signingPassword = System.getenv("GPG_SIGNING_PASSWORD") ?: ""
      if (!signingKey.isNullOrBlank()) {
        useInMemoryPgpKeys(signingKey, signingPassword)
        sign(publishing.publications["default"])
      }
    }
  }
}

val jacocoIgnoreProjects = listOf(
  "zygarde-bom-codegen",
  "zygarde-bom-codegen-test"
)
val subProjectsForJacoco = subprojects.filterNot {
  it.name in jacocoIgnoreProjects
}

task("covAll", JacocoReport::class) {
  executionData(
    fileTree(rootDir.absolutePath).include(
      *subProjectsForJacoco
        .map { "${it.name}/build/jacoco/*.exec" }
        .toTypedArray()
    )
  )
  sourceSets(*subProjectsForJacoco.map { it.sourceSets.getByName("main") }.toTypedArray())
  reports {
    html.required.set(true)
    xml.required.set(true)
  }

  dependsOn(
    *subProjectsForJacoco.map { it.tasks.getByName("test") }.toTypedArray()
  )

  task("lint") {
    dependsOn("ktlintFormat")
  }
}

task("lintc") {
  dependsOn("ktlintCheck")
}

tasks.getByName("publish").enabled = false
tasks.getByName("bootJar").enabled = false
tasks.getByName("jar").enabled = false

task("collectJacocoSourcePath", Exec::class) {
  val paths = subProjectsForJacoco.flatMap { it.sourceSets.getByName("main").allJava.srcDirs }.joinToString(" ")
  commandLine = listOf("echo", paths)
}

val checkRepoDocs = tasks.register("checkRepoDocs") {
  group = LifecycleBasePlugin.VERIFICATION_GROUP
  description = "Verifies local markdown links, mkdocs nav targets, and sample Gradle project paths"
  doLast {
    val errors = mutableListOf<String>()
    val mkdocsFile = file("mkdocs.yml")
    if (mkdocsFile.exists()) {
      val navMdRegex = Regex("""^\s*-\s+(?:[^:]+:\s*)?([^\s#]+\.md)\s*$""")
      mkdocsFile.readLines().forEachIndexed { idx, line ->
        val match = navMdRegex.find(line) ?: return@forEachIndexed
        val target = match.groupValues[1]
        if (!file("docs/$target").exists()) {
          errors += "mkdocs.yml:${idx + 1}: missing nav target docs/$target"
        }
      }
    }

    val docFiles = buildList {
      listOf("README.md", "AGENTS.md", "CLAUDE.md", ".github/copilot-instructions.md")
        .map { file(it) }
        .filter { it.exists() }
        .forEach { add(it) }
      listOf(".agents", "doc").map { file(it) }.filter { it.exists() }.forEach { dir ->
        dir.walkTopDown().filter { it.isFile && it.extension == "md" }.forEach { add(it) }
      }
      file("samples").takeIf { it.exists() }?.walkTopDown()
        ?.filter { it.isFile && it.name == "README.md" }
        ?.forEach { add(it) }
    }

    val linkRegex = Regex("""!?\[[^\]]*]\(([^)]+)\)""")
    val brokenSamplePathRegex = Regex(""":samples:todo-""")
    docFiles.forEach { mdFile ->
      var inCodeBlock = false
      mdFile.readLines().forEachIndexed { idx, line ->
        val trimmed = line.trimStart()
        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
          inCodeBlock = !inCodeBlock
        }
        if (brokenSamplePathRegex.containsMatchIn(line)) {
          errors += "${mdFile.relativeTo(rootDir)}:${idx + 1}: invalid Gradle sample path ':samples:todo-*' (samples are included at root)"
        }
        if (!inCodeBlock) {
          linkRegex.findAll(line).forEach { match ->
            val rawTarget = match.groupValues[1].trim().substringBefore(" ")
            if (
              rawTarget.isEmpty() ||
              rawTarget.startsWith("#") ||
              rawTarget.startsWith("http://") ||
              rawTarget.startsWith("https://") ||
              rawTarget.startsWith("mailto:")
            ) {
              return@forEach
            }
            val pathOnly = rawTarget.substringBefore("#")
            if (pathOnly.isNotEmpty()) {
              val resolved = File(mdFile.parentFile, pathOnly).normalize()
              if (!resolved.exists()) {
                errors += "${mdFile.relativeTo(rootDir)}:${idx + 1}: broken relative link '$rawTarget'"
              }
            }
          }
        }
      }
    }

    if (errors.isNotEmpty()) {
      throw GradleException("Repository documentation check failed:\n" + errors.joinToString("\n"))
    }
  }
}

tasks.named("check") {
  dependsOn(checkRepoDocs)
}

if (findProject(":todo-codegen-dsl-models") != null) {
  val dslCodegenProjectNames = listOf(
    ":todo-codegen-dsl-models",
    ":todo-codegen-dsl-apis",
    ":todo-codegen-dsl-graphql",
    ":todo-codegen-dsl-sql-api",
  )

  tasks.register("regenerateDslSamples") {
    group = "codegen"
    description = "Regenerates all tracked DSL sample modules in dependency order"
    dependsOn(dslCodegenProjectNames.map { "$it:run" })
  }

  val verifyDslRoot = layout.buildDirectory.dir("verify-dsl-samples")
  val trackedToGeneratedPairs = mutableListOf<Pair<File, File>>()
  val verifyTasks = dslCodegenProjectNames.map { projPath ->
    val suffix = projPath.removePrefix(":todo-codegen-dsl-").replaceFirstChar { it.uppercase() }
    tasks.register<JavaExec>("verifyDslSamples$suffix") {
      group = LifecycleBasePlugin.VERIFICATION_GROUP
      description = "Runs $projPath into a temp directory to verify tracked generated samples"
      val targetProj = project(projPath)
      val appExt = targetProj.extensions.getByType(JavaApplication::class.java)
      val mainSourceSet = targetProj.extensions.getByType(SourceSetContainer::class.java).getByName("main")
      dependsOn("$projPath:classes")
      if (projPath == ":todo-codegen-dsl-models") {
        dependsOn(":todo-src-core:kaptKotlin")
      }
      classpath = mainSourceSet.runtimeClasspath
      mainClass.set(appExt.mainClass)
      val rewrittenArgs = appExt.applicationDefaultJvmArgs.map { arg ->
        if (arg.startsWith("-D") && arg.contains(".write-to=")) {
          val prop = arg.substringBefore("=")
          val trackedDir = File(arg.substringAfter("="))
          val rel = trackedDir.relativeTo(rootDir).path
          val genDir = verifyDslRoot.get().file(rel).asFile
          trackedToGeneratedPairs += trackedDir to genDir
          "$prop=${genDir.absolutePath}"
        } else {
          arg
        }
      }
      jvmArgs(rewrittenArgs)
      doFirst {
        rewrittenArgs
          .filter { it.startsWith("-D") && it.contains(".write-to=") }
          .map { File(it.substringAfter("=")) }
          .forEach { dir ->
            dir.deleteRecursively()
            dir.mkdirs()
          }
      }
    }
  }

  val checkGeneratedDslSamples = tasks.register("checkGeneratedDslSamples") {
    group = LifecycleBasePlugin.VERIFICATION_GROUP
    description = "Fails if tracked samples/todo-multimodule-dsl/todo-dsl-generated-* differs from DSL generator output"
    dependsOn(verifyTasks)
    doLast {
      check(trackedToGeneratedPairs.isNotEmpty()) {
        "No DSL codegen write-to directories were discovered for verification."
      }
      val mismatches = mutableListOf<String>()
      trackedToGeneratedPairs.forEach { (trackedDir, genDir) ->
        fun collectFiles(base: File): Map<String, ByteArray> {
          if (!base.exists()) return emptyMap()
          return base.walkTopDown()
            .filter { it.isFile }
            .associate { it.relativeTo(base).path to it.readBytes() }
        }

        val trackedFiles = collectFiles(trackedDir)
        val genFiles = collectFiles(genDir)
        val relBase = trackedDir.relativeTo(rootDir).path
        (genFiles.keys - trackedFiles.keys).sorted().forEach { path ->
          mismatches += "MISSING tracked file: $relBase/$path"
        }
        (trackedFiles.keys - genFiles.keys).sorted().forEach { path ->
          mismatches += "EXTRA/STALE tracked file: $relBase/$path"
        }
        (trackedFiles.keys intersect genFiles.keys).sorted().forEach { path ->
          if (!trackedFiles.getValue(path).contentEquals(genFiles.getValue(path))) {
            mismatches += "MODIFIED tracked file: $relBase/$path"
          }
        }
      }
      if (mismatches.isNotEmpty()) {
        throw GradleException(
          "Tracked DSL generated samples are out of sync with generator/DSL sources.\n" +
            "Do not hand-edit samples/todo-multimodule-dsl/todo-dsl-generated-*; run `./gradlew regenerateDslSamples`.\n" +
            mismatches.joinToString("\n")
        )
      }
    }
  }

  tasks.named("check") {
    dependsOn(checkGeneratedDslSamples)
  }
}
