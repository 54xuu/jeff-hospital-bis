import { expect, test, type APIRequestContext } from "@playwright/test";

/**
 * 检验报告流转冒烟（接口级，自包含）：
 * 管理员登录 → 准备医院与临时审核员（lab_auditor）→ 录入报告 → 提交 →
 * 审核员登录 → 待办中通过 → 报告状态变为已通过。结束后删除临时账号。
 *
 * 完整的「提交→驳回→再提交→通过→撤回」由 `.tmp/verify/g16-flow.sh` 在真实后端上覆盖。
 */
const USERNAME = process.env.E2E_USERNAME ?? process.env.BIS_ADMIN_USERNAME ?? "admin";
const PASSWORD = process.env.E2E_PASSWORD ?? process.env.BIS_ADMIN_PASSWORD ?? "";
const BASE_URL = process.env.E2E_BASE_URL ?? `http://127.0.0.1:${process.env.E2E_PORT ?? 8848}`;

async function json<T>(response: Awaited<ReturnType<APIRequestContext["post"]>>): Promise<T> {
  const text = await response.text();
  expect(response.status(), `请求失败：${text}`).toBeLessThan(400);
  const body = JSON.parse(text) as { code: number; msg: string; data: T };
  expect(body.code, body.msg).toBe(0);
  return body.data;
}

async function loginAs(request: APIRequestContext, username: string, password: string) {
  await json(await request.post("/api/system/auth/login", { data: { username, password } }));
}

test.describe("检验报告流转", () => {
  test.skip(!PASSWORD, "未提供 E2E_PASSWORD，跳过需要真实登录的流转用例");

  test("录入报告并走完一次审核", async ({ request, playwright }) => {
    await loginAs(request, USERNAME, PASSWORD);
    const suffix = Date.now().toString().slice(-8);

    // 超级管理员不绑定医院：现建一个承载示例数据
    const hospital = await json<{ id: string }>(await request.post("/api/hospital", {
      data: { code: `SMOKE${suffix}`, name: `冒烟医院${suffix}`, status: 1 }
    }));

    // 临时审核员：带 lab_auditor 角色，才能收到待办
    const auditorName = `e2eaud${suffix}`;
    const auditorPassword = `Aa1!${suffix}x`;
    const auditor = await json<{ id: string }>(await request.post("/api/system/user", {
      data: {
        username: auditorName,
        displayName: "冒烟审核员",
        password: auditorPassword,
        status: 1,
        roleCodes: ["lab_auditor"],
        hospitalIds: [hospital.id]
      }
    }));

    try {
      const report = await json<{ id: string; status: string }>(await request.post("/api/lab/report", {
        data: {
          hospitalId: hospital.id,
          applyNo: `A${suffix}`,
          patientName: "冒烟患者",
          reportNo: `R${suffix}`,
          conclusion: "冒烟结论",
          items: [{ itemName: "白细胞", resultValue: "6.2", unit: "10^9/L", referenceRange: "4.0-10.0", sortOrder: 1 }]
        }
      }));
      expect(report.status).toBe("DRAFT");

      // 提交审核（管理员没有 hospitals，但实例医院取业务单据的医院）
      const submitted = await json<{ status: string; flowStatus: string }>(
        await request.post(`/api/lab/report/${report.id}/submit`)
      );
      expect(submitted.status).toBe("PENDING");
      expect(submitted.flowStatus).toBe("RUNNING");

      // 审核员独立会话：待办 → 通过
      const auditorContext = await playwright.request.newContext({ baseURL: BASE_URL });
      try {
        await loginAs(auditorContext, auditorName, auditorPassword);
        const todo = await json<{ list: Array<{ id: string; bizId: string }> }>(
          await auditorContext.get("/api/flow/todo?pageNo=1&pageSize=20")
        );
        const task = todo.list.find(item => item.bizId === report.id);
        expect(task, "审核员待办中应出现该报告").toBeTruthy();

        const approved = await json<{ status: string }>(await auditorContext.post("/api/flow/approve", {
          data: { taskId: task!.id, comment: "冒烟通过" }
        }));
        expect(approved.status).toBe("APPROVED");
      } finally {
        await auditorContext.dispose();
      }

      const detail = await json<{ status: string }>(await request.get(`/api/lab/report/${report.id}`));
      expect(detail.status).toBe("APPROVED");
    } finally {
      await request.delete(`/api/system/user/${auditor.id}`);
    }
  });
});
