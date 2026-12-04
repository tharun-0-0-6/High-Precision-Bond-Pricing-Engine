package integration;

import com.bondiq.BondIqApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
        classes = BondIqApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
class BondIqApplicationTest {

    @Test
    void applicationContextLoadsWithTestDatabase() {
    }
}
