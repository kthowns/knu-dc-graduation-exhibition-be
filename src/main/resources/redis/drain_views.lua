local all = redis.call('HGETALL', KEYS[1])
if #all > 0 then
    redis.call('DEL', KEYS[1])
end
return all
