import { reactive, ref, type Ref } from "vue";
import { message } from "@/utils/message";

/**
 * 分页列表的通用状态与加载逻辑：页码、每页条数、总数、加载状态与查询。
 *
 * <p>用法：`const { list, total, loading, pageNo, pageSize, load, reset } = usePagedList(fetcher)`，
 * 页面只需要写 fetcher（把分页参数与自己的查询条件拼接好）。
 */
export function usePagedList<T>(
  fetcher: (params: {
    pageNo: number;
    pageSize: number;
  }) => Promise<{ list: T[]; total: number }>,
  options: { immediate?: boolean } = {}
) {
  const list = ref([]) as Ref<T[]>;
  const total = ref(0);
  const loading = ref(false);
  const pageNo = ref(1);
  const pageSize = ref(10);

  async function load() {
    loading.value = true;
    try {
      const page = await fetcher({
        pageNo: pageNo.value,
        pageSize: pageSize.value
      });
      list.value = page.list;
      total.value = page.total;
    } catch (error) {
      message((error as Error)?.message || "加载列表失败", { type: "error" });
    } finally {
      loading.value = false;
    }
  }

  /** 条件变化后从头查 */
  function reset() {
    pageNo.value = 1;
    return load();
  }

  function handlePageNo(value: number) {
    pageNo.value = value;
    load();
  }

  function handlePageSize(value: number) {
    pageSize.value = value;
    pageNo.value = 1;
    load();
  }

  if (options.immediate !== false) {
    load();
  }

  return reactive({
    list,
    total,
    loading,
    pageNo,
    pageSize,
    load,
    reset,
    handlePageNo,
    handlePageSize
  });
}
