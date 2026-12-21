--[[
  限量发售抽签：原子性参与脚本
  ---------------------------------------------------------------
  原实现的问题（DropService.participate）：
      selectCount(是否已参与)  →  insert(参与记录)  →  update(人数+1)
  这三步彼此独立，没有锁也没有原子性。高并发下同一用户可重复插入，
  且"已参与判断"与"插入"之间的竞态会让参与数超过发售名额。

  本脚本在 Redis 单线程模型中一次性完成：
      1) 检查该用户是否已参与（SET 去重）
      2) 检查剩余名额是否 > 0
      3) 名额 -1 并记录用户
  三步要么全成功、要么全失败，从根本上杜绝超卖与重复参与。

  KEYS[1] = 库存/名额 key        tide:drop:stock:{dropId}
  KEYS[2] = 参与用户集合 key      tide:drop:users:{dropId}
  ARGV[1] = userId
  ARGV[2] = 过期秒数（防止冷数据常驻内存）

  返回：
      1  = 参与成功
      0  = 已参与过（重复提交）
     -1  = 名额已满
     -2  = 活动未初始化/不存在
--]]

-- 已参与过：直接返回，保证幂等
if redis.call('SISMEMBER', KEYS[2], ARGV[1]) == 1 then
    return 0
end

-- 活动未初始化（缓存里没有名额信息）
local stock = redis.call('GET', KEYS[1])
if not stock then
    return -2
end

-- 名额已满
if tonumber(stock) <= 0 then
    return -1
end

-- 扣减名额 + 记录用户（原子执行）
redis.call('DECR', KEYS[1])
redis.call('SADD', KEYS[2], ARGV[1])

-- 设置过期时间，避免活动结束后 key 永久占用内存
local ttl = tonumber(ARGV[2])
if ttl and ttl > 0 then
    redis.call('EXPIRE', KEYS[1], ttl)
    redis.call('EXPIRE', KEYS[2], ttl)
end

return 1