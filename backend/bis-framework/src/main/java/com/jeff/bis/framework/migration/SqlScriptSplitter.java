package com.jeff.bis.framework.migration;

import java.util.ArrayList;
import java.util.List;

/**
 * 达梦 SQL 脚本切分器：按 {@code ;} 切分语句，识别单引号字符串、双引号标识符、行注释与块注释，
 * 并支持 PL/SQL 块（{@code DECLARE ... BEGIN ... END;}、
 * {@code CREATE [OR REPLACE] PROCEDURE|FUNCTION|TRIGGER|PACKAGE ... BEGIN ... END;}）。
 *
 * <p>切分结果不包含结尾分号；仅含注释的语句会被丢弃。PL/SQL 块以 {@code END;} 结束，
 * 其后单独成行的 {@code /} 是块终结符，同样会被丢弃，不会拼到下一条语句的开头。
 * 除号不受影响：只有语句还没有任何内容时出现的 {@code /} 才被当作终结符。
 */
public final class SqlScriptSplitter {

    private static final String BLOCK_TERMINATOR = "/";

    private SqlScriptSplitter() {
    }

    public static List<String> split(String script) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        StringBuilder word = new StringBuilder();
        boolean blockMode = false;
        boolean bodyStarted = false;
        boolean maybeCreateBlock = false;
        boolean afterEnd = false;
        boolean firstWord = true;
        int depth = 0;

        int index = 0;
        int length = script.length();
        while (index < length) {
            char c = script.charAt(index);

            if (c == '-' && index + 1 < length && script.charAt(index + 1) == '-') {
                int lineEnd = script.indexOf('\n', index);
                index = lineEnd < 0 ? length : lineEnd;
                continue;
            }
            if (c == '/' && index + 1 < length && script.charAt(index + 1) == '*') {
                int commentEnd = script.indexOf("*/", index + 2);
                index = commentEnd < 0 ? length : commentEnd + 2;
                continue;
            }
            if (c == '\'' || c == '"') {
                index = appendQuoted(script, index, current);
                continue;
            }
            if (isIdentifierChar(c)) {
                word.append(c);
                index++;
                continue;
            }
            if (word.length() > 0) {
                String keyword = word.toString();
                word.setLength(0);
                current.append(keyword);
                boolean countDepth = true;
                if (firstWord) {
                    firstWord = false;
                    countDepth = false;
                    if ("BEGIN".equalsIgnoreCase(keyword)) {
                        blockMode = true;
                        bodyStarted = true;
                        depth = 1;
                    } else if ("DECLARE".equalsIgnoreCase(keyword)) {
                        blockMode = true;
                    } else if ("CREATE".equalsIgnoreCase(keyword)) {
                        maybeCreateBlock = true;
                    }
                } else if (maybeCreateBlock && isBlockObjectKeyword(keyword)) {
                    blockMode = true;
                    maybeCreateBlock = false;
                }
                if (blockMode && countDepth) {
                    boolean endClause = afterEnd && isEndClauseKeyword(keyword);
                    afterEnd = false;
                    if (!endClause) {
                        if (isOpenerKeyword(keyword)) {
                            depth++;
                            if ("BEGIN".equalsIgnoreCase(keyword)) {
                                bodyStarted = true;
                            }
                        } else if ("END".equalsIgnoreCase(keyword)) {
                            depth--;
                            afterEnd = true;
                        }
                    }
                }
            }

            if (c == '/' && current.toString().isBlank()) {
                // PL/SQL 块终结符：块已随 END; 输出，随后单独出现的 / 不属于下一条语句
                index++;
                continue;
            }

            if (c == ';') {
                if (blockMode && (!bodyStarted || depth > 0)) {
                    current.append(c);
                    index++;
                    continue;
                }
                addStatement(statements, current);
                current.setLength(0);
                blockMode = false;
                bodyStarted = false;
                maybeCreateBlock = false;
                afterEnd = false;
                firstWord = true;
                depth = 0;
                index++;
                continue;
            }

            current.append(c);
            index++;
        }
        if (word.length() > 0) {
            current.append(word);
        }
        addStatement(statements, current);
        return statements;
    }

    private static int appendQuoted(String script, int start, StringBuilder current) {
        char quote = script.charAt(start);
        int index = start;
        current.append(quote);
        index++;
        while (index < script.length()) {
            char c = script.charAt(index);
            current.append(c);
            index++;
            if (c == quote) {
                if (index < script.length() && script.charAt(index) == quote) {
                    current.append(quote);
                    index++;
                    continue;
                }
                break;
            }
        }
        return index;
    }

    private static boolean isIdentifierChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '$' || c == '#';
    }

    private static boolean isOpenerKeyword(String keyword) {
        return "BEGIN".equalsIgnoreCase(keyword)
                || "CASE".equalsIgnoreCase(keyword)
                || "IF".equalsIgnoreCase(keyword)
                || "LOOP".equalsIgnoreCase(keyword);
    }

    private static boolean isEndClauseKeyword(String keyword) {
        return "IF".equalsIgnoreCase(keyword)
                || "LOOP".equalsIgnoreCase(keyword)
                || "CASE".equalsIgnoreCase(keyword);
    }

    private static boolean isBlockObjectKeyword(String keyword) {
        return "PROCEDURE".equalsIgnoreCase(keyword)
                || "FUNCTION".equalsIgnoreCase(keyword)
                || "TRIGGER".equalsIgnoreCase(keyword)
                || "PACKAGE".equalsIgnoreCase(keyword);
    }

    private static void addStatement(List<String> statements, StringBuilder buffer) {
        String sql = buffer.toString().trim();
        if (sql.isEmpty() || BLOCK_TERMINATOR.equals(sql)) {
            return;
        }
        statements.add(sql);
    }
}
