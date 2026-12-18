# 全文检索模块（成员3）：Elasticsearch 8.x + IK 中文分词器镜像。
# IK 插件版本必须与 Elasticsearch 版本严格一致。
FROM elasticsearch:8.15.0

RUN bin/elasticsearch-plugin install -b \
    https://release.infinilabs.com/analysis-ik/stable/elasticsearch-analysis-ik-8.15.0.zip
