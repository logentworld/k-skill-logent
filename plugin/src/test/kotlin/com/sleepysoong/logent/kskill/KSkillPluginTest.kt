package com.sleepysoong.logent.kskill

import com.sleepysoong.logent.plugin.PluginSkillReadContext
import com.sleepysoong.logent.plugin.ProcessResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 공통 실행 지침과 카탈로그 메타데이터의 유효성을 확인해요. */
class KSkillPluginTest {
    @Test
    fun `빈 원문을 공통 지침만 있는 성공으로 반환하지 않아요`() = runBlocking {
        val host = FakePluginHost { _, _ -> Result.success(ProcessResult(0, " \n", false)) }
        val skill = KSkillPlugin().skills().first { it.name == "bunjang-search" }
        val result = requireNotNull(skill.read)(PluginSkillReadContext(host = host))
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun `실패한 프로세스의 부분 출력을 완성된 스킬로 반환하지 않아요`() = runBlocking {
        val host = FakePluginHost { _, _ ->
            Result.success(ProcessResult(127, "# 일부만 읽은 스킬 본문\n", false))
        }
        val skill = KSkillPlugin().skills().first { it.name == "foresttrip-vacancy" }
        val result = requireNotNull(skill.read)(PluginSkillReadContext(host = host))
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun `모든 카탈로그 설명은 자리표시자나 감싼 따옴표 없이 유효해야 해요`() {
        val placeholders = setOf("|", ">", "|-", ">-", "|+", ">+")
        assertTrue("카탈로그가 비어 있어요.", KSkillCatalog.entries.isNotEmpty())
        KSkillCatalog.entries.forEach { entry ->
            val desc = entry.description
            assertTrue("설명이 비었어요: ${entry.name}", desc.isNotBlank())
            assertTrue("설명이 500자를 넘어요: ${entry.name} (${desc.length})", desc.length <= 500)
            assertFalse("YAML 블록 마커가 그대로 들어갔어요: ${entry.name}", desc.trim() in placeholders)
            assertFalse(
                "작은따옴표로 감싸인 설명이에요: ${entry.name}",
                desc.startsWith("'") && desc.endsWith("'"),
            )
            assertFalse(
                "큰따옴표로 감싸인 설명이에요: ${entry.name}",
                desc.startsWith("\"") && desc.endsWith("\""),
            )
        }

        val byName = KSkillCatalog.entries.associateBy { it.name }
        assertTrue(byName.getValue("gongsijiga-search").description.contains("개별공시지가"))
        assertTrue(byName.getValue("housing-official-price").description.contains("공동주택가격"))
        assertTrue(byName.getValue("korean-humanizer").description.startsWith("AI가 쓴 티가 나는"))
    }

    @Test
    fun `프롬프트와 실행 환경 규칙은 browser_use와 computer_use를 코어 내장 도구로 안내해요`() = runBlocking {
        val plugin = KSkillPlugin()
        val prompt = plugin.promptSection()
        assertTrue(prompt.contains("Logent 코어 내장 browser_use와 computer_use"))
        assertFalse(prompt.contains("필수 의존 플러그인"))
        assertFalse(prompt.contains("browser-use와 computer-use를 필수로"))

        val host = FakePluginHost { _, _ -> Result.success(ProcessResult(0, "# 원본 본문", false)) }
        val skill = plugin.skills().first { it.name == "bunjang-search" }
        val body = requireNotNull(skill.read)(PluginSkillReadContext(host = host)).getOrThrow()
        assertTrue(body.contains("Logent 코어 내장 browser_use"))
        assertTrue(body.contains("Logent 코어 내장 computer_use"))
        assertFalse(body.contains("필수 의존 플러그인"))
    }
}
