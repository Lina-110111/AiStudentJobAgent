# 全文检索模块（成员3）：Elasticsearch 8.15.0 + IK 中文分词器镜像。
# IK 插件版本必须与 Elasticsearch 严格一致：plugin-descriptor.properties 中
# elasticsearch.version=8.15.0，ES 启动时强校验，不匹配会拒绝启动。
#
# 构建策略：IK 插件 ZIP 已随仓库分发（deploy/elasticsearch/plugins/），离线安装，
# 避免构建时依赖外部网络下载（实测国内源下载亦不稳定）。构建阶段校验 ZIP 的
# SHA256，不匹配则中断构建，防止文件损坏或被篡改。
FROM elasticsearch:8.15.0

ARG IK_VERSION=8.15.0
# 与仓库内 plugins/elasticsearch-analysis-ik-8.15.0.zip 比对的预期 SHA256
ARG IK_SHA256=8665F9E3D4EB6D2457C4C37594A5A78EEAC42D1BC46DE9A502B7038CB160D0DB

COPY --chown=elasticsearch:elasticsearch \
    plugins/elasticsearch-analysis-ik-${IK_VERSION}.zip /tmp/elasticsearch-analysis-ik.zip

# 1) 校验 SHA256（不匹配则 sha256sum -c 返回非零，构建失败）
# 2) 离线安装 IK 插件
# 3) 清理临时文件
RUN echo "${IK_SHA256}  /tmp/elasticsearch-analysis-ik.zip" | sha256sum -c - \
    && bin/elasticsearch-plugin install --batch file:///tmp/elasticsearch-analysis-ik.zip \
    && rm -f /tmp/elasticsearch-analysis-ik.zip
