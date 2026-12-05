package com.hkdaily.places.controller;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * CMS database console (phpMyAdmin-style): runs SQL directly.
 * <p>
 * ADMIN-only already (see SecurityConfig), plus extra safeguards:
 * SELECT caps at 500 rows, errors return the message only, never a stack trace.
 * <p>
 * Paste several statements at once (e.g. a whole INSERT dump): they are split
 * on semicolons and run one by one, all inside one transaction — any failure
 * rolls everything back, so there is never a half-imported state.
 * <p>
 * Note: every statement typed here runs immediately on the production DB. No undo.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminSqlController {

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    public AdminSqlController(JdbcTemplate jdbcTemplate,
                              PlatformTransactionManager transactionManager) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @PostMapping("/sql")
    public ResponseEntity<Map<String, Object>> run(@RequestBody Map<String, String> body) {
        String sql = body == null ? null : body.get("sql");
        if (sql == null || sql.isBlank()) {
            return badRequest("SQL 不可為空", -1);
        }
        final List<String> statements;
        try {
            statements = splitStatements(sql);
        } catch (IllegalArgumentException e) {
            return badRequest(e.getMessage(), -1);
        }
        if (statements.isEmpty()) {
            return badRequest("SQL 不可為空", -1);
        }

        final List<Map<String, Object>> results = new ArrayList<>();
        try {
            transactionTemplate.executeWithoutResult(status -> {
                for (int i = 0; i < statements.size(); i++) {
                    results.add(executeOne(statements.get(i), i));
                }
            });
        } catch (DataAccessException e) {
            // Transaction already rolled back; results holds the ones that succeeded before the failure (nothing was actually written)
            return badRequest(specificMessage(e), results.size());
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("statements", statements.size());
        resp.put("results", results);
        return ResponseEntity.ok(resp);
    }

    private Map<String, Object> executeOne(String st, int index) {
        String head = st.substring(0, Math.min(6, st.length())).toLowerCase();
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("index", index);
        if (head.startsWith("select") || head.startsWith("with")) {
            jdbcTemplate.setMaxRows(500);
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(st);
            List<String> columns = rows.isEmpty()
                    ? List.of()
                    : new ArrayList<>(rows.get(0).keySet());
            r.put("type", "select");
            r.put("columns", columns);
            r.put("rows", rows);
            r.put("rowCount", rows.size());
        } else {
            int n = jdbcTemplate.update(st);
            r.put("type", "update");
            r.put("updated", n);
        }
        return r;
    }

    /**
     * Splits several SQL statements on semicolons, without splitting inside:
     * single-quoted strings ('a;b', including '' escapes), double-quoted
     * identifiers ("a;b"), -- line comments, and /* block comments.
     * Note: does not handle PostgreSQL dollar-quoting ($$ ... $$) — run
     * function bodies separately.
     */
    static List<String> splitStatements(String sql) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        int i = 0;
        int n = sql.length();
        char quote = 0; // 0 = outside a string, otherwise ' or "
        while (i < n) {
            char c = sql.charAt(i);
            if (quote != 0) {
                cur.append(c);
                if (c == quote) {
                    if (i + 1 < n && sql.charAt(i + 1) == quote) {
                        cur.append(quote); // '' escape, not a closing quote
                        i += 2;
                        continue;
                    }
                    quote = 0;
                }
                i++;
                continue;
            }
            if (c == '\'' || c == '"') {
                quote = c;
                cur.append(c);
                i++;
                continue;
            }
            if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
                while (i < n && sql.charAt(i) != '\n') {
                    cur.append(sql.charAt(i));
                    i++;
                }
                continue;
            }
            if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*') {
                cur.append("/*");
                i += 2;
                while (i < n && !(sql.charAt(i) == '*' && i + 1 < n && sql.charAt(i + 1) == '/')) {
                    cur.append(sql.charAt(i));
                    i++;
                }
                if (i < n) {
                    cur.append("*/");
                    i += 2;
                }
                continue;
            }
            if (c == ';') {
                String stmt = cur.toString().strip();
                if (!stmt.isEmpty()) {
                    out.add(stmt);
                }
                cur.setLength(0);
                i++;
                continue;
            }
            cur.append(c);
            i++;
        }
        if (quote != 0) {
            throw new IllegalArgumentException("SQL 引號未閉合：有個 ' 或 \" 未閂");
        }
        String tail = cur.toString().strip();
        if (!tail.isEmpty()) {
            out.add(tail);
        }
        return out;
    }

    private static String specificMessage(DataAccessException e) {
        Throwable cause = e.getMostSpecificCause();
        if (cause != null && cause.getMessage() != null) {
            return cause.getMessage();
        }
        return e.getMessage() != null ? e.getMessage() : "SQL 執行失敗";
    }

    private static ResponseEntity<Map<String, Object>> badRequest(String msg, int failedAt) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", msg);
        body.put("failedAt", failedAt); // 0-based; -1 = not started yet
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }
}
