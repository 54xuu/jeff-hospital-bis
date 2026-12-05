import { http } from "@/api/http";

/** 字典类型 */
export interface DictTypeItem {
  id: string;
  code: string;
  name: string;
  status: number;
  remark?: string;
  createTime?: string;
}

/** 字典数据 */
export interface DictDataItem {
  id: string;
  typeCode: string;
  value: string;
  label: string;
  sortOrder: number;
  status: number;
  remark?: string;
}

export interface DictTypeForm {
  id?: string;
  code: string;
  name: string;
  status?: number;
  remark?: string;
}

export interface DictDataForm {
  id?: string;
  typeCode: string;
  value: string;
  label: string;
  sortOrder?: number;
  status: number;
  remark?: string;
}

/** 字典类型列表（需要 system:dict:list） */
export const listDictTypes = (keyword?: string) =>
  http.get<Array<DictTypeItem>>("/api/system/dict/type/list", {
    params: { keyword }
  });

export const createDictType = (data: DictTypeForm) =>
  http.post<DictTypeItem>("/api/system/dict/type", data);

export const updateDictType = (id: string, data: DictTypeForm) =>
  http.put<DictTypeItem>(`/api/system/dict/type/${id}`, data);

export const deleteDictType = (id: string) =>
  http.delete<void>(`/api/system/dict/type/${id}`);

/** 指定类型下的全部字典数据（管理页用，含停用） */
export const listDictData = (typeCode: string) =>
  http.get<Array<DictDataItem>>("/api/system/dict/data/list", {
    params: { typeCode }
  });

/** 业务下拉：指定类型下启用的字典数据（任何登录用户可用） */
export const listDictItems = (typeCode: string) =>
  http.get<Array<DictDataItem>>("/api/system/dict/items", {
    params: { typeCode }
  });

export const createDictData = (data: DictDataForm) =>
  http.post<DictDataItem>("/api/system/dict/data", data);

export const updateDictData = (id: string, data: DictDataForm) =>
  http.put<DictDataItem>(`/api/system/dict/data/${id}`, data);

export const deleteDictData = (id: string) =>
  http.delete<void>(`/api/system/dict/data/${id}`);
