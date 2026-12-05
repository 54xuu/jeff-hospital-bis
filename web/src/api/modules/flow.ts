import { http, type PageParams, type PageResult } from "@/api/http";

export interface FlowNode {
  id: string;
  seqNo: number;
  name: string;
  approveMode: "ANY" | "ALL";
  approverType: "ROLE" | "USER";
  approverValue: string;
  allowSelfApprove: boolean;
}

export interface FlowDefinition {
  id: string;
  bizType: string;
  name: string;
  status: number;
  remark?: string;
  nodes: Array<FlowNode>;
  createTime?: string;
}

export interface FlowTask {
  id: string;
  instanceId: string;
  bizType?: string;
  bizId?: string;
  title?: string;
  hospitalId?: string;
  seqNo: number;
  nodeName: string;
  status: string;
  initiatorName?: string;
  approverName?: string;
  comment?: string;
  submitTime?: string;
  handleTime?: string;
}

export interface FlowInstance {
  id: string;
  bizType: string;
  bizId: string;
  title: string;
  hospitalId: string;
  status: string;
  currentSeq: number;
  initiatorId: string;
  initiatorName?: string;
  submitTime?: string;
  endTime?: string;
  remark?: string;
  history: Array<FlowTask>;
}

export interface DefinitionForm {
  bizType: string;
  name: string;
  status?: number;
  remark?: string;
  nodes: Array<{
    seqNo: number;
    name: string;
    approveMode: "ANY" | "ALL";
    approverType: "ROLE" | "USER";
    approverValue: string;
    allowSelfApprove?: boolean;
  }>;
}

export const getFlowDefinitions = () =>
  http.get<Array<FlowDefinition>>("/api/flow/definition/list");

export const saveFlowDefinition = (data: DefinitionForm) =>
  http.post<FlowDefinition>("/api/flow/definition", data);

export const submitFlow = (data: {
  bizType: string;
  bizId: string;
  remark?: string;
}) => http.post<FlowInstance>("/api/flow/submit", data);

export const approveFlow = (data: { taskId: string; comment?: string }) =>
  http.post<FlowInstance>("/api/flow/approve", data);

export const batchApproveFlow = (data: {
  taskIds: Array<string>;
  comment?: string;
}) => http.post<Array<string>>("/api/flow/batch-approve", data);

export const rejectFlow = (data: { taskId: string; comment?: string }) =>
  http.post<FlowInstance>("/api/flow/reject", data);

export const withdrawFlow = (instanceId: string) =>
  http.post<FlowInstance>(`/api/flow/${instanceId}/withdraw`);

export const getFlowTodo = (params: PageParams) =>
  http.get<PageResult<FlowTask>>("/api/flow/todo", params);

export const getFlowDone = (params: PageParams) =>
  http.get<PageResult<FlowTask>>("/api/flow/done", params);

export const getFlowMine = (params: PageParams) =>
  http.get<PageResult<FlowInstance>>("/api/flow/mine", params);

export const getFlowDetail = (instanceId: string) =>
  http.get<FlowInstance>(`/api/flow/${instanceId}`);

export const getFlowByBiz = (bizType: string, bizId: string) =>
  http.get<FlowInstance | null>("/api/flow/by-biz", { bizType, bizId });
