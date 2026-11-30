## 改进方案

用户签到（Bitmap）和 UV 统计（HyperLogLog）
这两个也是黑马点评课程里很有代表性的 Redis 题：签到通常用 Bitmap，UV 统计通常用 HyperLogLog。当前仓库的控制器、实体和 SQL
表里都没有看到对应的签到/UV 模块；资源目录下 Lua 也只有秒杀脚本。

关注体系 + 探店博客 + Feed 流
黑马点评不只是“店铺点评”，它还有一条比较核心的社交链路：关注、共同关注、探店博客、Feed 推送、点赞排行榜。这个仓库当前的后端模块主要是
comment / favorite / shopRating / couponOrder 这一套，没有看到 blog、follow、feed 相关控制器、实体或表。

“Redis 数据结构展示面”还不够全
黑马点评课程项目的特点，是会把 Redis 的 String / Hash / Set / Bitmap / HyperLogLog / GEO / List / ZSet / Lua
都串到业务里。这个仓库目前 Redis 主要集中在：店铺缓存、店铺评分榜 ZSet、秒杀 Lua 原子校验；但像收藏、评论这些模块，更多还是数据库直写，不像黑马点评那样把
Redis 各种结构充分铺开。