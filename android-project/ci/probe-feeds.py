"""Non-blocking public API connectivity/schema probes. No user-specific data."""
import concurrent.futures, json, urllib.request, urllib.parse, xml.etree.ElementTree as ET
from datetime import date
UA='MIRA-TV-Launcher/1.6 (public endpoint CI probe; github.com/mukheleda-rgb/miratvlauncher)'
today=date.today().strftime('%d-%m-%Y')
cases={
 'Bing wallpaper-permitted':('https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=8&mkt=en-US',lambda b: len([x for x in json.loads(b)['images'] if x.get('wp') is True])),
 'Picsum Photos':('https://picsum.photos/v2/list?page=1&limit=10',lambda b: len([x for x in json.loads(b) if x.get('width',0)>x.get('height',0)])),
 'OpenFootball Premier League 2026/27':('https://raw.githubusercontent.com/openfootball/football.json/master/2026-27/en.1.json',lambda b:len(set(t for m in json.loads(b)['matches'] for t in (m['team1'],m['team2'])))),
 'Sports leagues':('https://www.thesportsdb.com/api/v1/json/123/all_leagues.php',lambda b: len(json.loads(b)['leagues'])),
 'League teams':('https://www.thesportsdb.com/api/v1/json/123/search_all_teams.php?l=English%20Premier%20League',lambda b: len(json.loads(b)['teams'])),
 'TheSportsDB':('https://www.thesportsdb.com/api/v1/json/123/searchteams.php?t=Arsenal',lambda b: len(json.loads(b)['teams'])),
 'AlAdhan':('https://api.aladhan.com/v1/timingsByCity/'+today+'?city=London&country=United%20Kingdom&method=3&school=0',lambda b: len(json.loads(b)['data']['timings'])),
 'BBC Arabic RSS':('https://feeds.bbci.co.uk/arabic/rss.xml',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'Al Jazeera Arabic RSS':('https://www.aljazeera.net/aljazeerarss/ar.xml',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'France 24 Arabic RSS':('https://www.france24.com/ar/rss',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'UN Arabic RSS':('https://news.un.org/feed/subscribe/ar/news/all/rss.xml',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'DW Arabic RSS':('https://rss.dw.com/rdf/rss-ar-all',lambda b: len(ET.fromstring(b).findall('{http://purl.org/rss/1.0/}item'))),
 'Al Jazeera English RSS':('https://www.aljazeera.com/xml/rss/all.xml',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'DW English RSS':('https://rss.dw.com/rdf/rss-en-all',lambda b: len(ET.fromstring(b).findall('{http://purl.org/rss/1.0/}item'))),
 'FRANCE24_SPORT_ARABIC':('https://www.france24.com/ar/%D8%B1%D9%8A%D8%A7%D8%B6%D8%A9/rss',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'FRANCE24_ECONOMY_ARABIC':('https://www.france24.com/ar/%D8%A7%D9%82%D8%AA%D8%B5%D8%A7%D8%AF/rss',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'FRANCE24_CULTURE_ARABIC':('https://www.france24.com/ar/%D8%AB%D9%82%D8%A7%D9%81%D8%A9/rss',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'BBC_SPORT_ENGLISH':('https://feeds.bbci.co.uk/sport/rss.xml',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'BBC_BUSINESS_ENGLISH':('https://feeds.bbci.co.uk/news/business/rss.xml',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'BBC_TECH_ENGLISH':('https://feeds.bbci.co.uk/news/technology/rss.xml',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'BBC_HEALTH_ENGLISH':('https://feeds.bbci.co.uk/news/health/rss.xml',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'BBC_CULTURE_ENGLISH':('https://feeds.bbci.co.uk/news/entertainment_and_arts/rss.xml',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'FRANCE24_SPORT_ENGLISH':('https://www.france24.com/en/sport/rss',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'FRANCE24_BUSINESS_ENGLISH':('https://www.france24.com/en/business-tech/rss',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
 'Team next events':('https://www.thesportsdb.com/api/v1/json/123/eventsnext.php?id=133604',lambda b:len(json.loads(b).get('events') or [])),
 'Open-Meteo':('https://geocoding-api.open-meteo.com/v1/search?name=London&count=3&language=en&format=json',lambda b: len(json.loads(b)['results'])),
}
def probe(item):
 name,(url,parse)=item
 try:
  with urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':UA}),timeout=15) as response:
   data=response.read(2*1024*1024)
   count=parse(data)
   return f'{name}: HTTP {response.status}, {count} records'
 except Exception as exc:
  return f'{name}: unavailable from CI ({type(exc).__name__}: {exc})'
with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
 for status in pool.map(probe,cases.items()): print(status)
