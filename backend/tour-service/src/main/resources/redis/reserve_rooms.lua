local remaining = tonumber(redis.call('get', KEYS[1]))
if remaining == nil then
  return -1
end

local requested = tonumber(ARGV[1])
if remaining >= requested then
  local next_remaining = remaining - requested
  redis.call('set', KEYS[1], next_remaining)
  return next_remaining
else
  return -2
end