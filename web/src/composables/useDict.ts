import { onMounted, ref } from "vue";
import { listDictItems, type DictDataItem } from "@/api/modules/dict";

/** 进程内缓存：同一类型在页面间共享，避免每个下拉都请求一次 */
const cache = new Map<string, DictDataItem[]>();

/**
 * 字典下拉数据：按类型取启用的选项。
 *
 * <p>数据在页面内只请求一次；字典管理页修改后刷新页面即可生效（后端缓存 10 分钟）。
 */
export function useDict(typeCode: string) {
  const items = ref<DictDataItem[]>(cache.get(typeCode) ?? []);
  const loading = ref(false);

  async function load() {
    loading.value = true;
    try {
      const data = await listDictItems(typeCode);
      cache.set(typeCode, data);
      items.value = data;
    } finally {
      loading.value = false;
    }
  }

  onMounted(() => {
    if (!cache.has(typeCode)) {
      load();
    }
  });

  /** 值 → 显示文本 */
  function labelOf(value?: string | null) {
    if (!value) return value ?? "";
    return items.value.find(item => item.value === value)?.label ?? value;
  }

  return { items, loading, labelOf, reload: load };
}

/** 清空字典缓存（字典管理页保存后调用） */
export function clearDictCache() {
  cache.clear();
}
