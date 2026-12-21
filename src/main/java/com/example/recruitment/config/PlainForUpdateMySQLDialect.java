package com.example.recruitment.config;

import org.hibernate.dialect.MySQLDialect;
import org.hibernate.dialect.RowLockStrategy;
import org.hibernate.dialect.lock.internal.MySQLLockingSupport;
import org.hibernate.dialect.lock.spi.LockingSupport;
import org.hibernate.engine.jdbc.dialect.spi.DialectResolutionInfo;

/**
 * MySQL dialect that locks rows with a plain {@code FOR UPDATE}. Hibernate's own dialect renders
 * {@code FOR UPDATE OF <alias>}, which TiDB (the deployed database) reads as a table name and rejects.
 */
public class PlainForUpdateMySQLDialect extends MySQLDialect {

	private static final LockingSupport LOCKING_SUPPORT = new MySQLLockingSupport() {
		@Override
		public RowLockStrategy getWriteRowLockStrategy() {
			return RowLockStrategy.NONE;
		}

		@Override
		public RowLockStrategy getReadRowLockStrategy() {
			return RowLockStrategy.NONE;
		}
	};

	public PlainForUpdateMySQLDialect(DialectResolutionInfo info) {
		super(info);
	}

	@Override
	public LockingSupport getLockingSupport() {
		return LOCKING_SUPPORT;
	}

	@Override
	protected boolean supportsAliasLocks() {
		return false;
	}
}
