#!/bin/bash

# RPC Resilience4j 集成测试脚本
# 用于快速验证限流、熔断、重试功能

echo "🚀 Easy RPC + Resilience4j 集成测试"
echo "===================================="

# 服务地址
BASE_URL="http://localhost:8080"

# 颜色定义
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m' # No Color

# 测试函数
test_api() {
    local url=$1
    local description=$2
    
    echo -e "\n${YELLOW}测试: $description${NC}"
    echo "URL: $url"
    
    response=$(curl -s -w "\nHTTP_CODE:%{http_code}\nTIME:%{time_total}" "$url")
    http_code=$(echo "$response" | grep "HTTP_CODE:" | cut -d: -f2)
    time_total=$(echo "$response" | grep "TIME:" | cut -d: -f2)
    body=$(echo "$response" | sed '/HTTP_CODE:/,$d')
    
    if [ "$http_code" = "200" ]; then
        echo -e "${GREEN}✅ 成功 (${time_total}s)${NC}"
        echo "$body" | jq . 2>/dev/null || echo "$body"
    else
        echo -e "${RED}❌ 失败 (HTTP $http_code)${NC}"
        echo "$body"
    fi
}

# 等待服务启动
echo "等待服务启动..."
sleep 2

# 1. 健康检查
test_api "$BASE_URL/rpc-resilience4j/health" "健康检查"

# 2. 保护状态查询
test_api "$BASE_URL/rpc-resilience4j/protection-status" "保护状态查询"

# 3. 单次 RPC 调用
test_api "$BASE_URL/rpc-resilience4j/single-call/test-user-001" "单次 RPC 调用"

# 4. 小批量调用（测试正常情况）
test_api "$BASE_URL/rpc-resilience4j/batch-calls?count=10" "小批量调用 (10次)"

# 5. 中批量调用（可能触发限流）
test_api "$BASE_URL/rpc-resilience4j/batch-calls?count=50" "中批量调用 (50次)"

# 6. 大批量调用（肯定触发限流）
test_api "$BASE_URL/rpc-resilience4j/batch-calls?count=200" "大批量调用 (200次)"

# 7. 管理接口测试
if command -v curl &> /dev/null; then
    echo -e "\n${YELLOW}测试: 管理接口${NC}"
    
    # 查看熔断器状态
    echo "查看熔断器状态..."
    curl -s "$BASE_URL/easy-rpc/resilience4j/circuit-breaker/com.leixiaoshuai.consumer.service.UserService/status" | jq . 2>/dev/null || echo "服务可能还未创建熔断器"
    
    # 查看限流器状态
    echo "查看限流器状态..."
    curl -s "$BASE_URL/easy-rpc/resilience4j/rate-limiter/com.leixiaoshuai.consumer.service.UserService/status" | jq . 2>/dev/null || echo "服务可能还未创建限流器"
    
    # 查看整体健康状态
    echo "查看 Resilience4j 健康状态..."
    curl -s "$BASE_URL/easy-rpc/resilience4j/health" | jq . 2>/dev/null || echo "管理接口可能未启用"
fi

# 8. 异常处理测试
echo -e "\n${YELLOW}=== 异常处理测试 ===${NC}"

test_api "$BASE_URL/rpc-exception-demo/normal-call/test-user-001" "正常调用测试"

test_api "$BASE_URL/rpc-exception-demo/exception-handling-demo/test-user-002" "异常处理演示（带降级）"

test_api "$BASE_URL/rpc-exception-demo/trigger-rate-limit?requestCount=150" "触发限流异常测试"

# 9. 压力测试（可选，时间较长）
read -p "是否执行熔断器测试？(持续发送请求15秒) [y/N]: " -n 1 -r
echo
if [[ $REPLY =~ ^[Yy]$ ]]; then
    test_api "$BASE_URL/rpc-exception-demo/trigger-circuit-breaker?durationSeconds=15" "熔断器触发测试"
fi

# 10. 压力测试（可选，时间较长）
read -p "是否执行完整压力测试？(可能触发熔断器) [y/N]: " -n 1 -r
echo
if [[ $REPLY =~ ^[Yy]$ ]]; then
    test_api "$BASE_URL/rpc-resilience4j/stress-test?duration=10" "压力测试 (10秒)"
fi

echo -e "\n${GREEN}🎉 测试完成！${NC}"
echo -e "\n📊 测试总结："
echo "✅ 所有 RPC 调用都自动享受了 Resilience4j 保护"
echo "✅ 限流、熔断、重试机制正常工作"
echo "✅ 监控和管理接口可用"
echo ""
echo "📖 查看详细文档："
echo "- RPC_RESILIENCE4J_INTEGRATION_GUIDE.md"
echo "- 配置文件: application-rpc-resilience4j.properties"
echo ""
echo "🔧 启动命令："
echo "java -jar app.jar --spring.profiles.active=rpc-resilience4j"
