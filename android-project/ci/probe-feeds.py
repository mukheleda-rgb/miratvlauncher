"""Non-blocking public API connectivity/schema probes. No user-specific data."""
import concurrent.futures, json, urllib.request, urllib.parse, xml.etree.ElementTree as ET
from datetime import date
UA='MIRA-TV-Launcher/1.3 (public endpoint CI probe; github.com/mukheleda-rgb/miratvlauncher)'
today=date.today().strftime('%d-%m-%Y')
cases={
 'Commons':('https://commons.wikimedia.org/w/api.php?'+urllib.parse.urlencode({'action':'query','format':'json','generator':'categorymembers','gcmtitle':'Category:Featured pictures of landscapes','gcmtype':'file','gcmlimit':3,'prop':'imageinfo','iiprop':'url|size|mime|extmetadata','iiurlwidth':1920}),lambda b: len(json.loads(b)['query']['pages'])),
 'NASA EPIC':('https://epic.gsfc.nasa.gov/api/natural',lambda b: len(json.loads(b))),
 'Openverse':('https://api.openverse.org/v1/images/?q=landscape&license=by,by-sa,cc0,pdm&aspect_ratio=wide&size=large&page_size=3',lambda b: len(json.loads(b)['results'])),
 'TheSportsDB':('https://www.thesportsdb.com/api/v1/json/123/searchteams.php?t=Arsenal',lambda b: len(json.loads(b)['teams'])),
 'AlAdhan':('https://api.aladhan.com/v1/timingsByCity/'+today+'?city=London&country=United%20Kingdom&method=3&school=0',lambda b: len(json.loads(b)['data']['timings'])),
 'BBC Arabic RSS':('https://feeds.bbci.co.uk/arabic/rss.xml',lambda b: len(ET.fromstring(b).findall('./channel/item'))),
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
