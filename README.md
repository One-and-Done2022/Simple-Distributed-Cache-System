# 简易分布式缓存系统

## 项目简介

这是一个基于 Java 实现的简易分布式缓存系统，支持多节点部署、一致性哈希数据分布、HTTP API 访问和节点间 RPC 通信。

## 系统架构

### 核心组件

1. **CacheServer** - 主服务器类
   - 提供 HTTP 服务接口
   - 处理客户端请求
   - 实现节点间 RPC 通信

2. **Cache/CacheImpl** - 缓存存储层
   - 使用 ConcurrentHashMap 保证线程安全
   - 提供 put/get/delete 基本操作

3. **ConsistentHash** - 一致性哈希算法
   - 实现数据在节点间的均匀分布
   - 使用虚拟节点（150个副本）提高负载均衡

### 技术特性

- **数据分布策略**：一致性哈希算法（Consistent Hashing）
- **并发控制**：ConcurrentHashMap 保证线程安全
- **节点通信**：基于 HTTP 的简单 RPC
- **HTTP 服务器**：Java 内置的 HttpServer

## 目录结构

```
SDCS/
├── src/
│   └── main/
│       └── java/
│           └── com/
│               └── sdcs/
│                   ├── CacheServer.java          # 主服务器类
│                   ├── cache/
│                   │   ├── Cache.java            # 缓存接口
│                   │   └── CacheImpl.java        # 缓存实现
│                   └── util/
│                       └── ConsistentHash.java   # 一致性哈希
├── pom.xml                                       # Maven 配置
├── Dockerfile                                    # Docker 镜像构建
├── compose.yaml                                  # Docker Compose 配置
├── sdcs-test.sh                                  # 测试脚本
└── README.md                                     # 本文档
```

## API 接口

### 1. 写入/更新缓存
```bash
POST /
Content-Type: application/json; charset=utf-8

curl -XPOST -H "Content-type: application/json" http://127.0.0.1:9527/ -d '{"myname": "电子科技大学@2023"}'
```

### 2. 读取缓存
```bash
GET /{key}

curl http://127.0.0.1:9527/myname
# 返回: {"myname": "电子科技大学@2023"}
```

### 3. 删除缓存
```bash
DELETE /{key}

curl -XDELETE http://127.0.0.1:9527/myname
# 返回: 1 (删除成功) 或 0 (键不存在)
```

## 快速开始


### 构建和运行


**启动docker服务（3个节点）**
```bash
cd SDCS

docker-compose up 
```

**运行测试脚本**
```bash
chmod +x sdcs-test.sh
./sdcs-test.sh 3
```


### 本地开发运行

```bash
# 编译项目
mvn clean package

# 启动节点1（端口9527）
java -jar target/distributed-cache-1.0.0-jar-with-dependencies.jar 9527 3

# 启动节点2（端口9528）
java -jar target/distributed-cache-1.0.0-jar-with-dependencies.jar 9528 3

# 启动节点3（端口9529）
java -jar target/distributed-cache-1.0.0-jar-with-dependencies.jar 9529 3
```

## 系统设计要点

### 1. 数据分布策略

使用**一致性哈希算法**实现数据在节点间的分布：

- 将每个节点映射到哈希环上的多个位置（虚拟节点）
- 对每个 key 计算哈希值，顺时针找到第一个节点
- 使用 150 个虚拟节点提高数据分布的均匀性

**优点**：
- 节点增减时，只影响相邻节点的数据
- 负载分布相对均匀
- 扩展性好

### 2. 节点间通信

当客户端访问的节点不是数据所在节点时：

```
客户端 -> 接入节点 -> [RPC] -> 目标节点 -> 接入节点 -> 客户端
```

- 接入节点通过一致性哈希确定目标节点
- 使用 HTTP 协议进行节点间通信（简化的 RPC）
- 目标节点处理请求后返回结果给接入节点
- 接入节点将结果返回给客户端

### 3. 并发控制

- 使用 `ConcurrentHashMap` 作为存储结构
- 支持高并发读写操作
- 无需额外的同步机制

### 4. 线程池

- HTTP 服务器使用固定大小的线程池（10个线程）
- 提高并发处理能力

## 测试结果

测试脚本 `sdcs-test.sh` 包含 6 个测试用例：

1. ✅ **test_set** - 写入 500 个键值对
2. ✅ **test_get** - 随机读取约 150 个键
3. ✅ **test_set again** - 再次写入（测试更新）
4. ✅ **test_delete** - 删除约 150 个键
5. ✅ **test_get_after_delete** - 验证删除后的读取
6. ✅ **test_delete_after_delete** - 再次删除已删除的键

## 性能优化

1. **一致性哈希**：减少节点变化时的数据迁移
2. **线程安全集合**：避免锁竞争
3. **连接复用**：HTTP 连接管理
4. **线程池**：复用线程资源


## 故障排查

### 端口被占用
```bash
# 查看端口占用
lsof -i :9527
# 或
netstat -tulpn | grep 9527
```

### Docker 构建失败
```bash
# 清理 Docker 缓存
docker system prune -a
# 重新构建
docker-compose build --no-cache
```

### 测试失败
```bash
# 查看日志
docker-compose logs
# 检查容器状态
docker-compose ps
```

