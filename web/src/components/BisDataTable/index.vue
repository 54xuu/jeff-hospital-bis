<script setup lang="ts">
import { computed, type PropType } from "vue";

/** 表格列配置：在 `el-table-column` 属性基础上增加 `slot`（具名插槽渲染该列） */
export interface BisTableColumn {
  prop?: string;
  label?: string;
  type?: string;
  /** 固定列宽 */
  width?: number | string;
  /** 长文本列使用 min-width + show-overflow-tooltip */
  minWidth?: number | string;
  align?: string;
  fixed?: boolean | string;
  showOverflowTooltip?: boolean;
  /** 指定后该列内容由同名插槽渲染 */
  slot?: string;
  [key: string]: unknown;
}

defineOptions({
  name: "BisDataTable",
  // 透传属性与事件到 el-table（如 highlight-current-row、@row-click）
  inheritAttrs: false
});

const props = defineProps({
  /** 表格数据 */
  data: {
    type: Array as PropType<Array<Recordable>>,
    default: () => []
  },
  /** 列配置 */
  columns: {
    type: Array as PropType<Array<BisTableColumn>>,
    default: () => []
  },
  /** 行主键（雪花 ID，字符串） */
  rowKey: {
    type: String,
    default: "id"
  },
  loading: {
    type: Boolean,
    default: false
  },
  /** 当前页码（从 1 开始） */
  pageNo: {
    type: Number,
    default: 1
  },
  /** 每页条数 */
  pageSize: {
    type: Number,
    default: 10
  },
  /** 总条数 */
  total: {
    type: Number,
    default: 0
  },
  /** 是否显示分页 */
  showPagination: {
    type: Boolean,
    default: true
  },
  /** 树形表格配置（传入后按树形渲染，如 `{ children: "children" }`） */
  treeProps: {
    type: Object as PropType<Recordable>,
    default: undefined
  },
  /** 树形表格是否默认展开全部节点 */
  defaultExpandAll: {
    type: Boolean,
    default: false
  }
});

const emit = defineEmits<{
  (e: "update:pageNo", value: number): void;
  (e: "update:pageSize", value: number): void;
  (e: "change"): void;
}>();

/** 去掉自定义的 `slot` 字段后再透传给 `el-table-column` */
const columnAttrs = (column: BisTableColumn) => {
  const { slot: _slot, ...rest } = column;
  return rest;
};

const currentPage = computed({
  get: () => props.pageNo,
  set: value => emit("update:pageNo", value)
});

const pageSizeModel = computed({
  get: () => props.pageSize,
  set: value => emit("update:pageSize", value)
});
</script>

<template>
  <div class="bis-data-table">
    <el-table
      v-loading="loading"
      :data="data"
      :row-key="rowKey"
      :tree-props="treeProps"
      :default-expand-all="defaultExpandAll"
      border
      stripe
      style="width: 100%"
      v-bind="$attrs"
    >
      <template #empty>
        <el-empty description="暂无数据" :image-size="80" />
      </template>
      <el-table-column
        v-for="(column, index) in columns"
        :key="column.prop || column.type || index"
        v-bind="columnAttrs(column)"
      >
        <template v-if="column.slot" #default="scope">
          <slot :name="column.slot" v-bind="scope" />
        </template>
      </el-table-column>
    </el-table>
    <div v-if="showPagination" class="bis-data-table__pagination">
      <el-pagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSizeModel"
        :page-sizes="[10, 20, 50, 100]"
        :total="total"
        layout="total, sizes, prev, pager, next"
        background
        @change="emit('change')"
      />
    </div>
  </div>
</template>

<style lang="scss" scoped>
.bis-data-table {
  &__pagination {
    display: flex;
    justify-content: flex-end;
    margin-top: 16px;
  }
}
</style>
