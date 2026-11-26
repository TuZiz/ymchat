# YmChat

YmChat 是一个面向生产环境的 Minecraft 聊天插件，通过 YAML 配置聊天规则，并在 Paper、Spigot、Arclight 与 Folia 上渲染可点击、可悬停的富文本聊天组件。

## 功能特性

- 按优先级匹配聊天格式
- 支持 `player op`、`perm "node"`、`world "name"` 等条件表达式
- 可选接入 PlaceholderAPI，占位符扩展不存在时保留原始文本
- 内置解析 LuckPerms 前缀 `%luckperms_prefix%`
- 支持 `command`、`suggest`、`url`、`copy` 点击动作
- 公共频道内联颜色与格式权限控制
- 玩家聊天颜色和名字颜色独立保存
- 原生颜色商店与仓库 GUI：
  - `/ymchat color shop|warehouse`
  - `/ymchat namecolor shop|warehouse`
- 使用 PlayerPoints 扣款，通过 LuckPerms 权限节点记录颜色所有权
- LuckPerms 授权失败时自动尝试退款
- 名字颜色标记：`{name_color}`、`{name_reset}`
- 大喇叭频道支持聊天栏、标题和 BossBar 三种广播模式
- 大喇叭余额支持 PostgreSQL 跨服存储与本地 YAML 回退
- 公共聊天关键词、价格、数量、坐标和时间高亮
- 展示物品、背包、末影箱与坐标：`/展示`、`[i]`、`:i:`、`[inv]`、`[ec]`、`[pos]`
- 通过共享快照编号跨服查看背包和末影箱
- 使用 `/ymchat logs` 查询跨服聊天记录
- 频道路由、频道权限和频道专属聊天格式
- 私聊、快捷回复和私聊监听
- 基于规则链的私聊格式
- 支持 `block`、`replace`、作用域、频道限制和正则表达式的聊天过滤
- `@mention` 高亮、声音与 ActionBar 通知
- 冷却时间、最大长度、大写比例和重复消息反刷屏
- 玩家独立调试追踪
- Folia 玩家调度器兼容
- 可通过 `Options.Force-Legacy` 启用纯文本兼容模式

## 运行环境与依赖

- Java 21
- 当前 Bukkit 编译基线：Spigot API `1.20.1`
- 支持 Paper、Spigot、Arclight 和 Folia
- 可选依赖：
  - PlaceholderAPI：解析第三方占位符
  - LuckPerms：前缀解析与颜色所有权授权
  - PlayerPoints：颜色商店扣款

颜色商店的购买功能需要 LuckPerms 和 PlayerPoints 同时可用；缺少任意一个时，普通聊天和已拥有颜色的使用不受影响，但无法完成新购买。

## 配置结构

默认安装使用紧凑的配置结构：

- `config.yml`：基础选项、频道切换、私聊、提及和聊天展示
- `colors.yml`：内联颜色权限、聊天颜色和名字颜色共用的固定颜色值
- `rules.yml`：反刷屏与聊天过滤规则
- `highlights.yml`：公共聊天关键词和正则高亮规则
- `channels/global.yml`：默认全服频道
- `channels/cross-server.yml`：跨服频道与 PostgreSQL 设置
- `channels/world.yml`：大喇叭频道与三种广播模式
- `channels/staff.yml`：管理频道
- `gui/color-menu.yml`：颜色商店与仓库布局、价格、材质和按钮
- `gui/megaphone.yml`：大喇叭菜单
- `gui/showcase-preview.yml`：背包和末影箱只读预览
- `gui/item-showcase.yml`：单件物品 3×9 只读预览
- `lang/zh_cn.yml`、`lang/en_us.yml`：语言文件
- `player-colors.yml`：运行时生成的玩家颜色偏好，不随插件打包
- `megaphones.yml`：未启用跨服数据库时的大喇叭本地余额

基础配置示例：

```yml
Options:
  Language: zh_cn
  Target: ALL
  Auto-Join: true
  Force-Legacy: false
  Debug: false

Channels:
  Show-Display: false
  Default: global
  Switch:
    Enabled: false
    Admin-Permission: 'ymchat.channel.admin'
    Cross-Server-Admin-Only: true
```

旧版本中通过 `Files` 指向 `config/` 拆分目录的配置仍可读取。YmChat 会在日志中给出迁移提示并在运行时合并配置，但不会自动覆盖、删除或移动服务器已有文件。

## 聊天格式

每个频道都可以在自己的文件中定义 `Format`。加载后，格式会合并到内部的 `Channels.Formats` 视图。

默认全服频道示例：

```yml
Format:
  id: default
  condition: ~
  priority: 100
  msg:
    default-color: '&f'
    hover: '&#B0B0B0发送时间: &#FFFFFF%server_time_H:mm:ss%'
  name:
    - text: '%luckperms_prefix%{name_color}%player_name%{name_reset}'
      hover: |-
        &#B0B0B0网络延迟: &#55E690%player_ping% 毫秒
        &#B0B0B0当前血量: &#FF6B6B%player_health_rounded% ❤
        &#FFD700点击提及这名玩家
      suggest: '@%player_name% '
  message:
    variants:
      - condition: 'perm "group.admin"'
        text: '&#FFFFFF: &#FF6B6B{message}'
      - text: '&#FFFFFF: &#E0E0E0{message}'
```

`%luckperms_prefix%` 放在 `{name_color}` 之前，因此玩家购买的名字颜色只作用于玩家名，不会覆盖权限组前缀颜色。

### 条件表达式

- `player op`
- `perm "node"`
- `!perm "node"`
- `world "world_name"`
- `placeholder "%some_placeholder%" equals "value"`
- `placeholder "%some_placeholder%" contains "value"`
- `placeholder "%some_placeholder%" startsWith "value"`
- `&&`
- `||`

## 占位符

YmChat 无需 PlaceholderAPI 即可解析：

- `%player_name%`
- `%player_displayname%`
- `%player_ping%`
- `%player_health_rounded%`
- `%luckperms_prefix%`
- `%server_time_<Java 时间格式>%`，例如 `%server_time_H:mm:ss%`

其他 `%...%` 或 `{...}` 占位符会交给 PlaceholderAPI。若 PlaceholderAPI、对应扩展或数据不存在，占位符可能保持原样。

安装 PlaceholderAPI 后，YmChat 会注册：

- `%ymchat_colored_name%`：完整着色的玩家名，支持固定 RGB 和逐字符渐变，末尾自动重置颜色

TAB 可将它用于玩家列表名称：

```yml
_DEFAULT_:
  customtabname: "%ymchat_colored_name%"
```

TAB 默认会按其 PlaceholderAPI 刷新周期重新读取该值；YmChat 只向异步读取方暴露线程安全快照。

## 颜色商店与仓库

商店和仓库是两个独立 GUI：

- 商店显示可购买颜色，点击未拥有颜色时使用 PlayerPoints 扣款
- 仓库只显示玩家已经拥有的颜色
- 聊天颜色与名字颜色分开购买、分开授权

打开命令：

```text
/ymchat color shop
/ymchat color warehouse
/ymchat namecolor shop
/ymchat namecolor warehouse
```

默认菜单布局：

```yml
Shape:
  - "####i###r"
  - "#vvvvvvv#"
  - "#vvvvvvv#"
  - "#vvvvvvv#"
  - "#vvvvvvv#"
  - "p##ox###n"
```

- `v`：中间 `7×4` 商品区，共 28 格
- `i`：顶行中间的菜单信息
- `r`：右上角恢复默认
- `p`、`n`：上一页、下一页
- `o`：脱下当前颜色
- `x`：关闭菜单
- `#`：背景边框

菜单价格在 `gui/color-menu.yml` 中配置：

```yml
Default-Price: 580
Price-Tiers:
  Legacy: 580
  RGB: 780
  Gradient: 980
Prices:
  rainbow: 1280
```

传统单色、RGB 单色和多色渐变会自动使用对应的 `Price-Tiers` 价格；`Prices.<颜色ID>` 可以覆盖任意单个颜色，未配置价格层级时回退到 `Default-Price`。

## 颜色配置

固定颜色统一定义在 `colors.yml` 的 `Colors.rgb-colors` 中。默认包含传统颜色 `0` 到 `f` 和一组 RGB/渐变颜色。

```yml
Colors:
  rgb-colors:
    - id: rainbow
      display: '&#FF5555彩虹渐变'
      value: '#FFFFFF'
      gradient:
        colors:
          - '#FF5555'
          - '#FFFF55'
          - '#55FF55'
          - '#55FFFF'
          - '#5555FF'

    - id: crimson
      display: '&#DC143C猩红色'
      value: '#DC143C'
```

默认权限根据颜色 ID 自动派生：

- 聊天颜色：`ymchat.color.<id>`
- 名字颜色：`ymchat.namecolor.<id>`

只有需要使用非默认权限节点时，才需要在颜色条目中显式配置：

```yml
chat-permission: 'custom.chat.crimson'
name-permission: 'custom.name.crimson'
```

删除一个颜色条目后，该颜色将不再出现在命令选择和菜单中。玩家不能直接使用未在 `colors.yml` 声明的任意颜色值。

## 命令

### 频道与基础状态

- `/channel <频道>`：切换当前聊天频道
- `/ymchat channel <频道>`：通过主命令切换频道
- `/ymchat join`：加入 YmChat 聊天处理
- `/ymchat leave`：退出 YmChat 聊天处理
- `/ymchat status`：查看当前插件和玩家状态
- `/ymchat reload`：重新加载配置
- `/ymchat debug [on|off]`：切换个人调试输出

### 私聊

- `/msg <玩家> <内容>`：发送私聊
- `/m <玩家> <内容>`：发送私聊
- `/tell <玩家> <内容>`：发送私聊
- `/w <玩家> <内容>`：发送私聊
- `/reply <内容>`：回复上一名私聊对象
- `/socialspy`：切换私聊监听

### 聊天颜色与名字颜色

- `/ymchat color`：查看当前聊天颜色和可用颜色
- `/ymchat color <颜色ID|off|reset>`：切换、关闭或重置聊天颜色
- `/ymchat color <shop|warehouse>`：打开聊天颜色商店或仓库
- `/ymchat namecolor`：查看当前名字颜色和可用颜色
- `/ymchat namecolor <颜色ID|off|reset>`：切换、关闭或重置名字颜色
- `/ymchat namecolor <shop|warehouse>`：打开名字颜色商店或仓库

### 大喇叭

- `/ymchat megaphone chat <内容>`：发送聊天栏广播
- `/ymchat megaphone title <内容>`：发送标题广播
- `/ymchat megaphone bossbar <内容>`：发送 BossBar 广播
- `/ymchat megaphone give <玩家> <数量>`：增加玩家大喇叭余额
- `/ymchat megaphone take <玩家> <数量>`：扣除玩家大喇叭余额

### 展示与日志

- `/展示`：展示主手物品
- `[i]`、`:i:`：在公共聊天中展示主手物品
- `[inv]`：在公共聊天中展示背包快照
- `[ec]`：在公共聊天中展示末影箱快照
- `[pos]`：在公共聊天中展示坐标
- `/ymchat logs [player:<玩家>] [channel:<频道>] [keyword:<关键词>] [since:<1h|24h|7d>] [page:<页码>] [limit:<数量>]`：查询跨服聊天日志

## 注意事项

- 当前使用 Spigot API `1.20.1` 作为 Bukkit 兼容基线；Paper/Folia 增强通过运行时探测启用，Arclight 上会回退到 Spigot 组件发送方式。
- Folia 下聊天渲染和投递会切换到玩家调度器，Paper/Spigot 下切换到普通服务器线程。
- 默认配置和 GUI 文案直接保存在对应 YAML 中，方便服主修改；旧版本的语言键引用仍会兼容解析。
- 名字颜色只有在格式中同时包含 `{name_color}` 和 `{name_reset}` 时才会生效。
- `/展示`、`[i]`、`:i:` 只读取主手物品。
- `[inv]`、`[ec]`、`[pos]` 仅在公共聊天中生效。
- 背包和末影箱预览为只读界面；启用跨服存储后可通过快照编号跨服打开。
- 插件不会在普通启动或重载时覆盖用户已经修改的运行时配置。

## 构建

Windows：

```powershell
.\gradlew.bat clean test jar
```

Linux/macOS：

```bash
./gradlew clean test jar
```

构建产物：

```text
build/libs/YmChat-1.0.0.jar
```
