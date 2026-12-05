import { onMounted, ref } from "vue";
import { getHospitalList, type HospitalItem } from "@/api/modules/hospital";

/** 医院下拉选项：多个页面共用，模块级缓存避免每次进页面都请求 */
let cache: Array<HospitalItem> | null = null;

export function useHospitalOptions() {
  const options = ref<Array<HospitalItem>>(cache ?? []);
  const loading = ref(false);

  async function load() {
    loading.value = true;
    try {
      options.value = await getHospitalList();
      cache = options.value;
    } finally {
      loading.value = false;
    }
  }

  function nameOf(id?: string) {
    return options.value.find(item => item.id === id)?.name ?? "—";
  }

  onMounted(() => {
    if (!cache) load();
  });

  /** 医院增删改后清缓存 */
  function reload() {
    cache = null;
    return load();
  }

  return { options, loading, nameOf, reload };
}
