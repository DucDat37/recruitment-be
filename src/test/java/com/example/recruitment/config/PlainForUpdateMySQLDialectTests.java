package com.example.recruitment.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;

import com.example.recruitment.entity.User;
import org.hibernate.LockMode;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.Test;

/**
 * Checks the SQL of a pessimistic lock without a database.
 *
 * <p>Uses a real entity: one declared here would be picked up by the entity scan of {@code RecruitmentBeApplicationTests},
 * whose schema validation then fails on the missing table.</p>
 */
class PlainForUpdateMySQLDialectTests {

	@Test
	void pessimisticLockDoesNotNameTheAlias() {
		List<String> statements = new ArrayList<>();
		StatementInspector stopBeforeJdbc = sql -> {
			statements.add(sql);
			throw new IllegalStateException("captured");
		};

		Configuration configuration = new Configuration().addAnnotatedClass(User.class)
				.setProperty("hibernate.dialect", PlainForUpdateMySQLDialect.class.getName())
				.setProperty("hibernate.boot.allow_jdbc_metadata_access", "false");
		configuration.setStatementInspector(stopBeforeJdbc);

		try (SessionFactory factory = configuration.buildSessionFactory();
				var session = factory.withOptions().connection(mock(Connection.class)).openSession()) {
			catchThrowable(() -> session.find(User.class, 1L, LockMode.PESSIMISTIC_WRITE));
		}

		assertThat(statements).singleElement().asString().endsWith("for update");
	}
}
