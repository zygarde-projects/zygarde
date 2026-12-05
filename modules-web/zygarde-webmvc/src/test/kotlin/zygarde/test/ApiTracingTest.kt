package zygarde.test

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient
import org.springframework.test.web.servlet.client.RestTestClient
import org.springframework.test.context.ActiveProfiles

@AutoConfigureRestTestClient
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = [ZygardeWebMvcTestApplication::class])
@ActiveProfiles("test")
class ApiTracingTest {
  @Autowired
  lateinit var client: RestTestClient

  @Test
  fun `get correct api id from tracing`() {
    client.get().uri("/apiId").exchange().expectStatus().isOk()
      .expectBody(String::class.java).isEqualTo("TestApi.getApiId")
  }
}
