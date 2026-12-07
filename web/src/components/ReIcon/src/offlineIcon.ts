// 这里存放本地图标，在 src/layout/index.vue 文件中加载，避免在首启动加载
import { getSvgInfo } from "@pureadmin/utils";
import { addIcon } from "@iconify/vue/dist/offline";

// https://icon-sets.iconify.design/ep/?keyword=ep
import EpUser from "~icons/ep/user?raw";
import EpSetting from "~icons/ep/setting?raw";
import EpHomeFilled from "~icons/ep/home-filled?raw";
import EpOfficeBuilding from "~icons/ep/office-building?raw";
import EpCoin from "~icons/ep/coin?raw";
import EpConnection from "~icons/ep/connection?raw";

// https://icon-sets.iconify.design/ri/?keyword=ri
import RiSearchLine from "~icons/ri/search-line?raw";
import RiInformationLine from "~icons/ri/information-line?raw";
import RiOrganizationChart from "~icons/ri/organization-chart?raw";
import RiUserThreeLine from "~icons/ri/user-3-line?raw";
import RiIdCardLine from "~icons/ri/id-card-line?raw";
import RiTaskLine from "~icons/ri/task-line?raw";
import RiFlowChart from "~icons/ri/flow-chart?raw";
import RiShieldUserLine from "~icons/ri/shield-user-line?raw";
import RiUserSettingsLine from "~icons/ri/user-settings-line?raw";
import RiBookTwoLine from "~icons/ri/book-2-line?raw";
import RiTeamLine from "~icons/ri/team-line?raw";
import RiTimerLine from "~icons/ri/timer-line?raw";
import RiLoginCircleLine from "~icons/ri/login-circle-line?raw";
import RiFileSearchLine from "~icons/ri/file-search-line?raw";

const icons = [
  // Element Plus Icon: https://github.com/element-plus/element-plus-icons
  ["ep/user", EpUser],
  ["ep/setting", EpSetting],
  ["ep/home-filled", EpHomeFilled],
  ["ep/office-building", EpOfficeBuilding],
  ["ep/coin", EpCoin],
  ["ep/connection", EpConnection],
  // Remix Icon: https://github.com/Remix-Design/RemixIcon
  ["ri/search-line", RiSearchLine],
  ["ri/information-line", RiInformationLine],
  ["ri/organization-chart", RiOrganizationChart],
  ["ri/user-3-line", RiUserThreeLine],
  ["ri/id-card-line", RiIdCardLine],
  ["ri/task-line", RiTaskLine],
  ["ri/flow-chart", RiFlowChart],
  ["ri/shield-user-line", RiShieldUserLine],
  ["ri/user-settings-line", RiUserSettingsLine],
  ["ri/book-2-line", RiBookTwoLine],
  ["ri/team-line", RiTeamLine],
  ["ri/timer-line", RiTimerLine],
  ["ri/login-circle-line", RiLoginCircleLine],
  ["ri/file-search-line", RiFileSearchLine]
];

/**
 * 本地菜单图标
 * 菜单在路由 meta.icon 中以字符串形式引用（如 `ep/office-building`），
 * 必须在此处用 addIcon 注册，否则侧边栏折叠时图标空白
 */
icons.forEach(([name, icon]) => {
  addIcon(name as string, getSvgInfo(icon as string));
});
