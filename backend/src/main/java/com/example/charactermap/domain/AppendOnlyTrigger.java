package com.example.charactermap.domain;

import org.h2.api.Trigger;

import java.sql.Connection;
import java.sql.SQLException;

/** H2(내 컴퓨터·시험)에서 admin_removal을 덧붙이기만 하게 막는다. Postgres는 V6의 plpgsql 트리거가 같은 일을 한다. */
public class AppendOnlyTrigger implements Trigger {
    @Override
    public void fire(Connection conn, Object[] oldRow, Object[] newRow) throws SQLException {
        throw new SQLException("admin_removal is append-only");
    }
}
