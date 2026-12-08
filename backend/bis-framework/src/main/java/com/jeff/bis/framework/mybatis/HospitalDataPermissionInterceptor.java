package com.jeff.bis.framework.mybatis;

import com.baomidou.mybatisplus.core.plugins.InterceptorIgnoreHelper;
import com.baomidou.mybatisplus.core.toolkit.PluginUtils;
import com.baomidou.mybatisplus.extension.plugins.handler.DataPermissionHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.DataPermissionInterceptor;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.delete.Delete;
import net.sf.jsqlparser.statement.select.Join;
import net.sf.jsqlparser.statement.select.PlainSelect;
import net.sf.jsqlparser.statement.update.Update;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;

import java.sql.Connection;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 医院数据自动隔离拦截器：按 {@link HospitalScopeTableRegistry} 给隔离表追加授权医院条件。
 *
 * <p>非超级管理员查询 {@code DEPT}、{@code PATIENT} 等隔离表时，SQL 会自动带上
 * {@code HOSPITAL_ID IN (授权医院)}；按 ID 读外院数据、改外院数据同样被拦下。
 * 业务代码里的显式校验（{@code assertHospitalAccess}）保留作兜底与友好报错，两者互为双保险。
 *
 * <p>以下情况不加条件：没有登录态（启动初始化、定时任务、迁移）与超级管理员；
 * 全局表（用户、角色、权限、审计）原样放行；<b>未登记的表直接报错</b>。
 *
 * <p>条件在 {@link #setWhere} 里按「当前 SELECT 涉及的表」拼装，而不是依赖父类的
 * {@code buildTableExpression} 回调：MyBatis-Plus 3.5.18 配 JSqlParser 5 时，普通 SELECT 实际走的是
 * {@code setWhere} + handler 这条路径，父类的回调不会触发（实测：条件一个都没加上，查询照旧返回外院数据）。
 * 重写 {@code setWhere} 时顺带解决了另一个漏洞：{@code SELECT COUNT(*) FROM PATIENT} 这类没有 WHERE 的语句
 * 在父类实现里会被整条跳过。
 *
 * <p>需要临时绕过的语句（例如后台任务按 ID 批量修复）用 MyBatis-Plus 的
 * {@code @InterceptorIgnore(dataPermission = "true")} 标注 Mapper 方法。
 */
public class HospitalDataPermissionInterceptor extends DataPermissionInterceptor {

    private final HospitalScopeTableRegistry registry;
    private final HospitalScopeProvider scopeProvider;

    public HospitalDataPermissionInterceptor(HospitalScopeTableRegistry registry,
                                            HospitalScopeProvider scopeProvider) {
        // 父类要求 handler 非空，但这里不用它生成条件：表信息只有 setWhere 能拿到
        super(NO_CONDITION);
        this.registry = registry;
        this.scopeProvider = scopeProvider;
    }

    /** 父类实现会调用它；本类重写 setWhere，不依赖该回调 */
    private static final DataPermissionHandler NO_CONDITION = (where, mappedStatementId) -> null;

    /**
     * UPDATE / DELETE 的单表条件：MyBatis-Plus 的更新、删除路径经由此回调（或
     * {@link #getUpdateOrDeleteExpression}）拼接条件，两个入口都要覆盖。
     */
    @Override
    public Expression buildTableExpression(Table table, Expression where, String mappedStatementId) {
        return conditionFor(table);
    }

    /**
     * UPDATE / DELETE 的改写：父类的 {@code beforePrepare} 在 MyBatis-Plus 3.5.18 + JSqlParser 5 下不会把条件
     * 落到最终 SQL（实测：语句原样下发），这里直接解析并重写 BoundSql，覆盖改、删两条写路径。
     */
    @Override
    public void beforePrepare(StatementHandler statementHandler, Connection connection, Integer transactionTimeout) {
        PluginUtils.MPStatementHandler mpStatementHandler = PluginUtils.mpStatementHandler(statementHandler);
        MappedStatement mappedStatement = mpStatementHandler.mappedStatement();
        SqlCommandType commandType = mappedStatement.getSqlCommandType();
        if (commandType != SqlCommandType.UPDATE && commandType != SqlCommandType.DELETE) {
            return;
        }
        if (InterceptorIgnoreHelper.willIgnoreDataPermission(mappedStatement.getId())) {
            return;
        }
        PluginUtils.MPBoundSql boundSql = mpStatementHandler.mPBoundSql();
        String rewritten = rewriteWriteStatement(boundSql.sql());
        if (rewritten != null) {
            boundSql.sql(rewritten);
        }
    }

    /**
     * 给 UPDATE / DELETE 加医院条件；不需要改写时返回 {@code null}。
     */
    String rewriteWriteStatement(String sql) {
        try {
            Statement statement = CCJSqlParserUtil.parse(sql);
            if (statement instanceof Update update) {
                String condition = conditionSql(update.getTable());
                if (condition == null) {
                    return null;
                }
                update.setWhere(combinedWhere(update.getWhere(), condition));
            } else if (statement instanceof Delete delete) {
                String condition = conditionSql(delete.getTable());
                if (condition == null) {
                    return null;
                }
                delete.setWhere(combinedWhere(delete.getWhere(), condition));
            } else {
                return null;
            }
            return statement.toString();
        } catch (JSQLParserException ex) {
            throw new IllegalStateException("医院数据范围改写失败，拒绝执行原语句：" + sql, ex);
        }
    }

    private static Expression combinedWhere(Expression where, String condition) {
        return parseCondition(where == null ? condition : "(" + where + ") AND (" + condition + ")");
    }

    @Override
    protected void setWhere(PlainSelect plainSelect, String whereSegment) {
        List<String> conditions = conditionsOf(tablesOf(plainSelect));
        if (conditions.isEmpty()) {
            return;
        }
        String condition = String.join(" AND ", conditions);
        // 原 WHERE 可能含 OR，必须整体加括号后再 AND；拼好整条表达式重新解析，避开 JSqlParser 父子节点的构造差异
        String where = plainSelect.getWhere() == null
                ? condition
                : "(" + plainSelect.getWhere() + ") AND (" + condition + ")";
        plainSelect.setWhere(parseCondition(where));
    }

    /**
     * 多条表的医院条件；不需要限制的表不产生条件。
     */
    private List<String> conditionsOf(List<Table> tables) {
        List<String> conditions = new ArrayList<>();
        for (Table table : tables) {
            String condition = conditionSql(table);
            if (condition != null) {
                conditions.add(condition);
            }
        }
        return conditions;
    }

    /**
     * 单张表的医院条件 SQL；不需要限制时返回 {@code null}。
     */
    private String conditionSql(Table table) {
        if (table == null || table.getName() == null) {
            return null;
        }
        String column = registry.scopeColumn(table.getName());
        if (column == null) {
            return null;
        }
        HospitalScopeProvider.HospitalScope scope = scopeProvider.currentScope();
        if (scope == null) {
            return null;
        }
        // 一个院区都没有授权时查不到任何数据，而不是不加条件
        String hospitalCondition = inCondition(table, column, scope.hospitalIds());
        String deptColumn = registry.deptColumn(table.getName());
        if (deptColumn == null || !scope.deptRestricted()) {
            return hospitalCondition;
        }
        // 角色只绑定了科室：在院区条件之上再收窄到科室（含子科室）
        String deptCondition = inCondition(table, deptColumn, scope.deptIds());
        return hospitalCondition + " AND " + deptCondition;
    }

    /**
     * 生成 {@code <列> IN (...)}；集合为空时返回恒假条件。
     */
    private static String inCondition(Table table, String column, List<Long> values) {
        if (values.isEmpty()) {
            return "1 = 0";
        }
        String qualifiedColumn = table.getAlias() == null
                ? column
                : table.getAlias().getName() + "." + column;
        return qualifiedColumn + " IN (" + values.stream()
                .map(String::valueOf).collect(Collectors.joining(", ")) + ")";
    }

    /**
     * 单表的医院条件表达式（供 UPDATE / DELETE 路径使用）；不需要限制时返回 {@code null}。
     */
    private Expression conditionFor(Table table) {
        String condition = conditionSql(table);
        return condition == null ? null : parseCondition(condition);
    }

    private static Expression parseCondition(String condition) {
        try {
            return CCJSqlParserUtil.parseCondExpression(condition);
        } catch (JSQLParserException ex) {
            throw new IllegalStateException("医院数据范围条件生成失败：" + condition, ex);
        }
    }

    /**
     * 当前 SELECT 直接涉及的表：FROM 的表与各 JOIN 的表。
     *
     * <p>派生表（子查询）由父类的遍历处理其内部语句，这里只看本层的基础表。
     */
    private static List<Table> tablesOf(PlainSelect plainSelect) {
        List<Table> tables = new ArrayList<>();
        if (plainSelect.getFromItem() instanceof Table from) {
            tables.add(from);
        }
        if (plainSelect.getJoins() != null) {
            for (Join join : plainSelect.getJoins()) {
                if (join.getRightItem() instanceof Table joined) {
                    tables.add(joined);
                }
            }
        }
        return tables;
    }
}
