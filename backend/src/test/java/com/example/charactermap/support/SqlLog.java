package com.example.charactermap.support;

import org.hibernate.resource.jdbc.spi.StatementInspector;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Hibernate가 DB로 보내는 SQL을 모두 모은다 (시험용).
 * spring.jpa.properties.hibernate.session_factory.statement_inspector로 건다.
 */
public class SqlLog implements StatementInspector {
    private static final List<String> LOG = new ArrayList<>();
    /** photo 칸 자체 (photo_type·photo_version은 아님: _는 단어 글자라 \b가 걸리지 않는다). */
    public static final Pattern PHOTO = Pattern.compile("\\bphoto\\b", Pattern.CASE_INSENSITIVE);

    @Override
    public String inspect(String sql) {
        synchronized (LOG) { LOG.add(sql); }
        return sql;
    }

    public static void clear() { synchronized (LOG) { LOG.clear(); } }

    public static List<String> all() { synchronized (LOG) { return List.copyOf(LOG); } }

    /** select 문 가운데 photo 칸을 꺼내거나 조건에 쓰는 것. */
    public static List<String> photoSelects(List<String> sql) {
        return sql.stream().filter(s -> s.stripLeading().toLowerCase().startsWith("select") && PHOTO.matcher(s).find()).toList();
    }
}
