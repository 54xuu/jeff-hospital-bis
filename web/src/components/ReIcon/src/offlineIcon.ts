// 这里存放本地图标，在 src/layout/index.vue 文件中加载，避免在首启动加载
import { getSvgInfo } from "@pureadmin/utils";
import { addIcon } from "@iconify/vue/dist/offline";

// https://icon-sets.iconify.design/ep/?keyword=ep
import EpUser from "~icons/ep/user?raw";
import EpSetting from "~icons/ep/setting?raw";
import EpHomeFilled from "~icons/ep/home-filled?raw";
import EpOfficeBuilding from "~icons/ep/office-building?raw";

// https://icon-sets.iconify.design/ri/?keyword=ri
import RiSearchLine from "~icons/ri/search-line?raw";
import RiInformationLine from "~icons/ri/information-line?raw";
import RiOrganizationChart from "~icons/ri/organization-chart?raw";

const icons = [
  // Element Plus Icon: https://github.com/element-plus/element-plus-icons
  ["ep/user", EpUser],
  ["ep/setting", EpSetting],
  ["ep/home-filled", EpHomeFilled],
  ["ep/office-building", EpOfficeBuilding],
  // Remix Icon: https://github.com/Remix-Design/RemixIcon
  ["ri/search-line", RiSearchLine],
  ["ri/information-line", RiInformationLine],
  ["ri/organization-chart", RiOrganizationChart]
];

/**
 * 本地菜单图标
 * 菜单在路由 meta.icon 中以字符串形式引用（如 `ep/office-building`），
 * 必须在此处用 addIcon 注册，否则侧边栏折叠时图标空白
 */
icons.forEach(([name, icon]) => {
  addIcon(name as string, getSvgInfo(icon as string));
});
