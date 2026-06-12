import re

with open('LocalSentimentServiceTest.java', 'r') as f:
    content = f.read()

# Fix line 113 - the broken sed result
content = content.replace(
    'double normalScore = Math.abs(new Post() {{ setStockCode("600519"); }} , "利好").getScore());',
    'Sentiment s1 = service.predict(new Post(), "利好");\n        Sentiment s2 = service.predict(new Post(), "非常利好");\n        double normalScore = Math.abs(s1.getScore());\n        double intenseScore = Math.abs(s2.getScore());'
)

# Fix other getScore() calls that need Post parameter
content = content.replace(
    'service.predict("有点利好").getScore()',
    'service.predict(new Post(), "有点利好").getScore()'
)
content = content.replace(
    'service.predict("利好").getScore()',
    'service.predict(new Post(), "利好").getScore()'
)
content = content.replace(
    'service.predict("涨停利好").getScore()',
    'service.predict(new Post(), "涨停利好").getScore()'
)
content = content.replace(
    'service.predict("不看好下跌").getScore()',
    'service.predict(new Post(), "不看好下跌").getScore()'
)

with open('LocalSentimentServiceTest.java', 'w') as f:
    f.write(content)

print("Done")
