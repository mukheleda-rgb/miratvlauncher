"""Non-blocking public API connectivity/schema probes. No user-specific data."""
import concurrent.futures, json, urllib.request, urllib.parse, xml.etree.ElementTree as ET
from datetime import date
UA='MIRA-TV-Launcher/1.6 (public endpoint CI probe; github.com/mukheleda-rgb/miratvlauncher)'
today=date.today().strftime('%d-%m-%Y')
cases={
 'Bing wallpaper-permitted':('https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=8&mkt=en-US',lambda b: len([x for x in json.loads(b)['images'] if x.get('wp') is True])),
 'NASA Images':('https://images-api.nasa.gov/search?q=nebula&media_type=image&page_size=5',lambda b: len(json.loads(b)['collection']['items'])),
 'Wikimedia Commons':('https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit=5&gsrsearch=landscape%20filetype%3Abitmap&prop=imageinfo&iiprop=url%7Csize%7Cextmetadata&iiurlwidth=1920',lambda b: len(json.loads(b)['query']['pages'])),
 'Openverse':('https://api.openverse.org/v1/images/?q=mountain%20landscape&license=cc0,pdm,by,by-sa&mature=false&page_size=5',lambda b: len(json.loads(b)['results'])),
 'Art Institute':('https://api.artic.edu/api/v1/artworks/search?q=landscape&query%5Bterm%5D%5Bis_public_domain%5D=true&limit=5&fields=id,title,image_id,is_public_domain',lambda b: len(json.loads(b)['data'])),
 'Met Museum':('https://collectionapi.metmuseum.org/public/collection/v1.1/search?hasImages=true&q=landscape&limit=5',lambda b: len(json.loads(b)['objectIDs'])),
 'Picsum Photos':('https://picsum.photos/v2/list?page=1&limit=10',lambda b: len([x for x in json.loads(b) if x.get('width',0)>x.get('height',0)])),
 'Cleveland Museum of Art':('https://openaccess-api.clevelandart.org/api/artworks/?q=landscape&cc0=1&has_image=1&limit=5',lambda b: len(json.loads(b)['data'])),
 'Wikimedia POTD':('https://commons.wikimedia.org/w/api.php?action=parse&format=json&page=Template:Potd/'+date.today().isoformat()+'&prop=images',lambda b: len(json.loads(b).get('parse',{}).get('images',[]))),
 'Library of Congress':('https://www.loc.gov/photos/?q=landscape&fo=json&fa=online-format:image%7Caccess-restricted:false&c=10',lambda b: len(json.loads(b).get('results',[]))),
 'OpenFootball Premier League 2026/27':('https://raw.githubusercontent.com/openfootball/football.json/master/2026-27/en.1.json',lambda b:len(set(t for m in json.loads(b)['matches'] for t in (m['team1'],m['team2'])))),
 'NASA EPIC':('https://epic.gsfc.nasa.gov/api/natural',lambda b: len(json.loads(b))),
 'Sports leagues':('https://www.thesportsdb.com/api/v1/json/123/all_leagues.php',lambda b: len(json.loads(b)['leagues'])),
 'League teams':('https://www.thesportsdb.com/api/v1/json/123/search_all_teams.php?l=English%20Premier%20League',lambda b: len(json.loads(b)['teams'])),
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
