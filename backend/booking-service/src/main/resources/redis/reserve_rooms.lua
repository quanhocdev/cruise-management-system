local remaining = tonumber(redis.call('get', KEYS[1]))
if remaining == nil then
    return -1
end

local requested = tonumber(ARGV[1])
if remaining >= requested then
    redis.call('set', KEYS[1], remaining - requested)
    return remaining - requested
else
    return -2
end