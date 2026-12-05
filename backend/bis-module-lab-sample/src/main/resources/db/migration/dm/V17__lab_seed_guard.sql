-- G16 补丁：清理没有对应流程定义的孤立节点，并为已有定义补默认节点。
-- 背景：V16 的节点种子的判重条件是「定义 ID + 顺序」，当同业务类型的定义已存在（例如开发期手工建过）
-- 时，定义种子会跳过、节点种子却会插入，形成挂在不存在定义下的孤立节点。

DELETE FROM WF_NODE WHERE DEFINITION_ID NOT IN (SELECT ID FROM WF_DEFINITION);

-- 已有定义但一个节点都没有时，补默认节点（不覆盖已配置的节点）
INSERT INTO WF_NODE (ID, DEFINITION_ID, SEQ_NO, NAME, APPROVE_MODE, APPROVER_TYPE, APPROVER_VALUE, ALLOW_SELF_APPROVE)
SELECT 950000000000000012, d.ID, 1, '检验审核', 'ANY', 'ROLE', 'lab_auditor', 0
  FROM WF_DEFINITION d
 WHERE d.BIZ_TYPE = 'lab_report'
   AND NOT EXISTS (SELECT 1 FROM WF_NODE n WHERE n.DEFINITION_ID = d.ID);
