import { expect, test, type APIRequestContext } from "@playwright/test";

/**
 * 各业务模块的增删改冒烟（接口级）：医院 → 科室 → 患者 → 员工 → 字典。
 * 数据用随机后缀，测试结束按逆序删除；不依赖预置业务数据。
 */
const USERNAME = process.env.E2E_USERNAME ?? process.env.BIS_ADMIN_USERNAME ?? "admin";
const PASSWORD = process.env.E2E_PASSWORD ?? process.env.BIS_ADMIN_PASSWORD ?? "";

async function json<T>(response: Awaited<ReturnType<APIRequestContext["post"]>>): Promise<T> {
  const text = await response.text();
  expect(response.status(), `请求失败：${text}`).toBeLessThan(400);
  const body = JSON.parse(text) as { code: number; msg: string; data: T };
  expect(body.code, body.msg).toBe(0);
  return body.data;
}

test.describe("业务模块增删改", () => {
  test.skip(!PASSWORD, "未提供 E2E_PASSWORD，跳过需要真实登录的模块用例");

  test("医院、科室、患者、员工、字典的增改删", async ({ request }) => {
    await json(await request.post("/api/system/auth/login", { data: { username: USERNAME, password: PASSWORD } }));
    const suffix = Date.now().toString().slice(-8);

    const hospital = await json<{ id: string; name: string }>(await request.post("/api/hospital", {
      data: { code: `E2EH${suffix}`, name: `E2E医院${suffix}`, status: 1 }
    }));

    const dept = await json<{ id: string }>(await request.post("/api/dept", {
      data: { hospitalId: hospital.id, code: `D${suffix}`, name: "E2E科室", status: 1 }
    }));

    const patient = await json<{ id: string }>(await request.post("/api/patient", {
      data: {
        hospitalId: hospital.id,
        patientNo: `P${suffix}`,
        name: "E2E患者",
        gender: "male",
        status: 1
      }
    }));

    const staff = await json<{ id: string }>(await request.post("/api/staff", {
      data: { hospitalId: hospital.id, staffNo: `S${suffix}`, name: "E2E员工", status: 1 }
    }));

    const dictType = await json<{ id: string; code: string }>(await request.post("/api/system/dict/type", {
      data: { code: `e2e_${suffix}`, name: `E2E字典${suffix}`, status: 1 }
    }));
    await json(await request.post("/api/system/dict/data", {
      data: { typeCode: dictType.code, value: "v1", label: "值一", sortOrder: 1, status: 1 }
    }));

    // 改：医院名称、科室名称、患者姓名、员工姓名
    await json(await request.put(`/api/hospital/${hospital.id}`, {
      data: { code: `E2EH${suffix}`, name: `E2E医院${suffix}-改`, status: 1 }
    }));
    await json(await request.put(`/api/dept/${dept.id}`, {
      data: { hospitalId: hospital.id, code: `D${suffix}`, name: "E2E科室-改", status: 1 }
    }));
    await json(await request.put(`/api/patient/${patient.id}`, {
      data: { hospitalId: hospital.id, patientNo: `P${suffix}`, name: "E2E患者改", gender: "male", status: 1 }
    }));
    await json(await request.put(`/api/staff/${staff.id}`, {
      data: { hospitalId: hospital.id, staffNo: `S${suffix}`, name: "E2E员工改", status: 1 }
    }));

    const patientDetail = await json<{ name: string }>(await request.get(`/api/patient/${patient.id}`));
    expect(patientDetail.name).toBe("E2E患者改");

    // 查：列表能查到
    const staffPage = await json<{ total: number }>(
      await request.get(`/api/staff/page?pageNo=1&pageSize=10&keyword=S${suffix}`)
    );
    expect(staffPage.total).toBeGreaterThanOrEqual(1);

    // 删：逆序清理（科室删除要求先删下级，这里没有下级）
    await json(await request.delete(`/api/system/dict/type/${dictType.id}`));
    await json(await request.delete(`/api/staff/${staff.id}`));
    await json(await request.delete(`/api/patient/${patient.id}`));
    await json(await request.delete(`/api/dept/${dept.id}`));
    await json(await request.delete(`/api/hospital/${hospital.id}`));
  });
});
