package com.jeff.bis.framework.mybatis;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 医院数据范围表登记：哪些表按医院隔离、按哪一列隔离，哪些表是全局表。
 *
 * <p>数据权限拦截器对每条 SQL 的每张表都要能查到归属：已登记为隔离表的追加医院条件，
 * 已登记为全局表的原样放行，<b>未登记的表直接报错</b>——新表忘了登记会立刻暴露，而不是悄悄跨院泄露数据。
 *
 * <p>新增带医院范围的表时，在所属模块里贡献一条 {@link HospitalScopeContributor} 登记（列名通常是
 * {@code HOSPITAL_ID}）；新增与医院无关的表登记为全局表。两种登记都写在这里而不是散落在 Mapper 上，
 * 便于一次看清全部边界。
 */
public class HospitalScopeTableRegistry {

    private final Map<String, String> isolatedTables = new ConcurrentHashMap<>();
    private final Map<String, String> deptColumns = new ConcurrentHashMap<>();
    private final Set<String> globalTables = ConcurrentHashMap.newKeySet();

    /**
     * 登记按医院隔离的表。
     *
     * @param table       表名（不区分大小写，不要带模式名）
     * @param scopeColumn 用于与授权医院比较的列名，通常是 {@code HOSPITAL_ID}；
     *                    医院表自身用主键 {@code ID}
     */
    public void registerIsolated(String table, String scopeColumn) {
        isolatedTables.put(normalize(table), normalize(scopeColumn));
    }

    /**
     * 登记按医院隔离、同时支持科室级收窄的表。
     *
     * @param table       表名（不区分大小写）
     * @param scopeColumn 院区范围列，通常是 {@code HOSPITAL_ID}
     * @param deptColumn  科室范围列：科室表用主键 {@code ID}，业务表用 {@code DEPT_ID}
     */
    public void registerIsolatedWithDept(String table, String scopeColumn, String deptColumn) {
        isolatedTables.put(normalize(table), normalize(scopeColumn));
        deptColumns.put(normalize(table), normalize(deptColumn));
    }

    /**
     * 登记与医院无关的全局表（用户、角色、权限、字典、审计、版本记录等）。
     */
    public void registerGlobal(String... tables) {
        for (String table : tables) {
            globalTables.add(normalize(table));
        }
    }

    /**
     * 隔离表的范围列；全局表返回 {@code null}；未登记的表抛出异常。
     *
     * @throws IllegalStateException 表未登记为隔离表或全局表
     */
    public String scopeColumn(String table) {
        String name = normalize(table);
        String column = isolatedTables.get(name);
        if (column != null) {
            return column;
        }
        if (globalTables.contains(name)) {
            return null;
        }
        throw new IllegalStateException("数据范围未登记：表 " + name
                + " 既不是隔离表也不是全局表。带医院范围的表请通过 HospitalScopeContributor 登记（通常是 HOSPITAL_ID 列），"
                + "与医院无关的表登记为全局表。");
    }

    /**
     * 隔离表的科室范围列；未登记科室列或全局表返回 {@code null}。
     */
    public String deptColumn(String table) {
        String name = normalize(table);
        if (globalTables.contains(name) || !isolatedTables.containsKey(name)) {
            return null;
        }
        return deptColumns.get(name);
    }

    public boolean isRegistered(String table) {
        String name = normalize(table);
        return isolatedTables.containsKey(name) || globalTables.contains(name);
    }

    /**
     * 当前登记的隔离表（表名 → 范围列），供启动日志与测试查看。
     */
    public Map<String, String> isolatedTables() {
        return new TreeMap<>(isolatedTables);
    }

    /**
     * 当前登记的全局表，供启动日志与测试查看。
     */
    public Set<String> globalTables() {
        return new TreeSet<>(globalTables);
    }

    static String normalize(String name) {
        return name == null ? "" : name.replace("\"", "").trim().toUpperCase(Locale.ROOT);
    }

    /**
     * 供测试与日志使用的清单描述。
     */
    public List<String> describeIsolated() {
        return isolatedTables().entrySet().stream()
                .map(entry -> entry.getKey() + "(" + entry.getValue() + ")")
                .toList();
    }
}
