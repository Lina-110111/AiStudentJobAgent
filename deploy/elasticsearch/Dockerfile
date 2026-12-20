# 全文检索模块（成员3）：Elasticsearch 8.x + IK 中文分词器镜像。
# IK 插件版本必须与 Elasticsearch 版本严格一致。
# 插件 ZIP 由开发者预先下载到本地 plugins 目录（已被 .gitignore 忽略），构建阶段离线安装。
FROM elasticsearch:8.15.0

COPY --chown=elasticsearch:elasticsearch \
    plugins/elasticsearch-analysis-ik-8.15.0.zip /tmp/elasticsearch-analysis-ik-8.15.0.zip
RUN bin/elasticsearch-plugin install --batch \
        file:///tmp/elasticsearch-analysis-ik-8.15.0.zip \
    && rm -f /tmp/elasticsearch-analysis-ik-8.15.0.zip
