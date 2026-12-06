package zygarde.codegen.ksp

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.kspSourcesDir
import com.tschuchort.compiletesting.symbolProcessorProviders
import com.tschuchort.compiletesting.useKsp2
import io.kotest.matchers.shouldBe
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.jetbrains.kotlin.config.JvmTarget
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource
import zygarde.codegen.processor.ZygardeJpaProcessor

@OptIn(ExperimentalCompilerApi::class)
class ZygardeJpaKaptKspParityTest {
  private fun compileKapt(fixturePath: String): Map<String, String> {
    val fixture = ClassPathResource(fixturePath).file
    val result = KotlinCompilation().apply {
      sources = listOf(SourceFile.kotlin(fixture.name, fixture.readText()))
      jvmTarget = JvmTarget.JVM_25.description
      annotationProcessors = listOf(ZygardeJpaProcessor())
      inheritClassPath = true
    }.compile()
    result.exitCode shouldBe KotlinCompilation.ExitCode.OK
    return result.generatedFiles
      .filter { it.isFile && it.extension == "kt" }
      .associate { it.name to it.readText() }
  }

  private fun compileKsp(fixturePath: String): Map<String, String> {
    val fixture = ClassPathResource(fixturePath).file
    val compilation = KotlinCompilation().apply {
      sources = listOf(SourceFile.kotlin(fixture.name, fixture.readText()))
      useKsp2()
      jvmTarget = JvmTarget.JVM_25.description
      symbolProcessorProviders = mutableListOf(ZygardeJpaKspProcessorProvider())
      inheritClassPath = true
    }
    val result = compilation.compile()
    result.exitCode shouldBe KotlinCompilation.ExitCode.OK
    return compilation.kspSourcesDir.walkTopDown()
      .filter { it.isFile && it.extension == "kt" }
      .associate { it.name to it.readText() }
  }

  private fun extractNormalizedFunSignatures(ktSource: String): List<String> {
    val normalized = ktSource.replace(Regex("""\s+"""), " ")
    val regex = Regex("""(@Deprecated\([^)]*\)\s+)?public fun (?:<[^>]+>\s+)?[\w.]+\([^)]*\)\s*:\s*[^={]+""")
    return regex.findAll(normalized)
      .map { it.value.trim().replace(Regex("""\s+"""), " ").replace(", )", ")") }
      .sorted()
      .toList()
  }

  @Test
  fun `kapt and ksp generate identical unscoped DAO files and extension signatures`() {
    val kaptFiles = compileKapt("codegen/jpa/TestGenerateDao.kt")
    val kspFiles = compileKsp("codegen/jpa/TestGenerateDao.kt")

    kspFiles.keys shouldBe kaptFiles.keys

    listOf("SimpleBookDaoExtensions.kt", "AutoIntIdBookDaoExtensions.kt").forEach { fileName ->
      extractNormalizedFunSignatures(kspFiles.getValue(fileName)) shouldBe
        extractNormalizedFunSignatures(kaptFiles.getValue(fileName))
    }
  }

  @Test
  fun `kapt and ksp generate identical scoped DAO files and extension signatures`() {
    val kaptFiles = compileKapt("codegen/jpa/TestGenerateScopedQuery.kt")
    val kspFiles = compileKsp("codegen/jpa/TestGenerateScopedQuery.kt")

    kspFiles.keys shouldBe kaptFiles.keys

    listOf("ScopedOrderDaoExtensions.kt", "AdvancedScopedOrderDaoExtensions.kt").forEach { fileName ->
      extractNormalizedFunSignatures(kspFiles.getValue(fileName)) shouldBe
        extractNormalizedFunSignatures(kaptFiles.getValue(fileName))
    }
  }
}
