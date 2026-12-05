import { http, type PageParams, type PageResult } from "@/api/http";

export interface LabItem {
  id?: string;
  itemName: string;
  resultValue?: string;
  unit?: string;
  referenceRange?: string;
  sortOrder?: number;
}

export interface LabReportItem {
  id: string;
  hospitalId: string;
  applyId: string;
  patientName: string;
  reportNo: string;
  conclusion?: string;
  status: string;
  items: Array<LabItem>;
  flowInstanceId?: string;
  flowStatus?: string;
  createTime?: string;
}

export interface LabReportForm {
  id?: string;
  hospitalId: string;
  applyNo: string;
  patientName: string;
  reportNo: string;
  conclusion?: string;
  items: Array<LabItem>;
}

export const getLabReportPage = (
  params: PageParams & { hospitalId?: string; keyword?: string }
) => http.get<PageResult<LabReportItem>>("/api/lab/report/page", params);

export const getLabReport = (id: string) =>
  http.get<LabReportItem>(`/api/lab/report/${id}`);

export const createLabReport = (data: LabReportForm) =>
  http.post<LabReportItem>("/api/lab/report", data);

export const updateLabReport = (id: string, data: LabReportForm) =>
  http.put<LabReportItem>(`/api/lab/report/${id}`, data);

export const submitLabReport = (id: string) =>
  http.post<LabReportItem>(`/api/lab/report/${id}/submit`);
