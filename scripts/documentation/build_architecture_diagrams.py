"""Create editable SVG architecture figures; rasterize with bundled sharp."""
from pathlib import Path
from html import escape

ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/diagrams/source'
OUT.mkdir(parents=True,exist_ok=True)
NAVY='#203F52'; MUTED='#516775'; PURPLE='#7B4C92'; GREEN='#247452'

class Diagram:
    def __init__(self,height):
        self.parts=[f'<svg xmlns="http://www.w3.org/2000/svg" width="1000" height="{height}" viewBox="0 0 1000 {height}">',
          '<defs>'+''.join(f'<marker id="{n}" markerWidth="9" markerHeight="9" refX="8" refY="4.5" orient="auto-start-reverse"><path d="M0,0 L9,4.5 L0,9 Z" fill="{c}"/></marker>' for n,c in [('arrow',NAVY),('future',PURPLE),('return',GREEN)])+'</defs>',
          f'<rect width="1000" height="{height}" fill="white"/>']
    def text(self,x,y,lines,size=24,anchor='middle',color=NAVY,bold=False,halo=False):
        if isinstance(lines,str):lines=lines.split('\n')
        backdrop=' stroke="white" stroke-width="7" stroke-linejoin="round" paint-order="stroke"' if halo else ''
        self.parts.append(f'<text x="{x}" y="{y}" text-anchor="{anchor}" font-family="Arial, sans-serif" font-size="{size}" font-weight="{700 if bold else 400}" fill="{color}"{backdrop}>'+''.join(f'<tspan x="{x}" dy="{0 if i==0 else size*1.25}">{escape(line)}</tspan>' for i,line in enumerate(lines))+'</text>')
    def box(self,x,y,w,h,title,sub='',future=False):
        stroke=PURPLE if future else NAVY
        dash=' stroke-dasharray="9 6"' if future else ''
        self.parts.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="12" fill="{ "#FAF5FC" if future else "#EEF4F7"}" stroke="{stroke}" stroke-width="2.5"{dash}/>')
        title_lines=title.split('\n'); sub_lines=sub.split('\n') if sub else []
        total=len(title_lines)*29+len(sub_lines)*25
        top=y+(h-total)/2+23
        self.text(x+w/2,top,title_lines,size=24,bold=True,color=stroke)
        if sub_lines:self.text(x+w/2,top+len(title_lines)*29+5,sub_lines,size=21,color=MUTED)
    def frame(self,x,y,w,h,label,fill='#FBFCFD'):
        self.parts.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="14" fill="{fill}" stroke="#C7D3DA" stroke-width="2"/>')
        self.text(x+20,y+31,label,size=22,anchor='start',bold=True)
    def arrow(self,path,label=None,x=0,y=0,dashed=False,kind='arrow',both=False):
        color={'arrow':NAVY,'future':PURPLE,'return':GREEN}[kind]
        dash=' stroke-dasharray="8 6"' if dashed else ''
        self.parts.append(f'<path d="{path}" fill="none" stroke="{color}" stroke-width="2.5" marker-end="url(#{kind})"'+(f' marker-start="url(#{kind})"' if both else '')+dash+'/>')
        if label:self.text(x,y,label,size=21,color=color,halo=True)
    def save(self,name):
        (OUT/(name+'.svg')).write_text('\n'.join(self.parts+['</svg>']),encoding='utf-8')

# Implemented communication and deployment boundaries.
d=Diagram(960)
d.box(270,30,460,105,'Phone and account panel','React UI in the browser')
d.box(270,215,460,105,'Next.js API proxy','localhost:3000')
d.arrow('M500 135 V215',both=True)
d.text(760,165,['Form requests','Plain text / JSON'],21,anchor='start')
d.box(770,235,205,105,'Menu files','Backend resources')
d.frame(30,410,940,305,'')
d.text(500,441,'Spring Boot application   localhost:8080',22,bold=True)
d.arrow('M500 320 V375 H180 V470','HTTP request / response',330,363,both=True)
d.box(65,470,240,110,'Controllers','USSD + account APIs')
d.box(375,470,250,110,'Session','coordinator')
d.box(695,470,240,110,'Menu engine','UssdService')
d.arrow('M305 525 H375')
d.text(340,508,'USSD',18)
d.arrow('M625 525 H695')
d.arrow('M870 340 V390 H815 V470','Load prompts',700,380)
d.box(65,610,300,85,'Account reads','Accounts + purchase history')
d.arrow('M185 580 V610')
d.box(695,620,240,70,'Purchase service')
d.arrow('M815 580 V620')
d.text(510,650,['Session locks and','checkpoint coordination'],20)
d.frame(30,775,940,165,'')
d.text(500,806,'Docker Compose data services',22,bold=True)
d.box(60,825,475,95,'PostgreSQL   localhost:5434','Accounts, purchases, durable checkpoints')
d.box(645,825,295,95,'Redis   localhost:6379','Session mirror + TTL')
d.arrow('M300 715 V825',both=True)
d.text(155,752,'JPA / JDBC',21)
d.arrow('M790 715 V825')
d.text(890,750,'After commit',21)
d.save('implemented-architecture')

# Confirmation and retry safety. Browser and proxy are grouped for readability.
d=Diagram(980)
for x,title,sub,w in [(125,'Browser via','Next.js proxy',210),(405,'Spring Boot','Menu + purchase logic',230),(655,'PostgreSQL','Durable records',210),(900,'Redis','Session mirror',170)]:
    d.box(x-w/2,20,w,95,title,sub)
    d.parts.append(f'<path d="M{x} 115 V185 M{x} 235 V900" stroke="#B9C7D0" stroke-width="2" stroke-dasharray="7 7"/>')
d.frame(280,185,505,435,'One database transaction',fill='none')
def message(a,b,y,label,kind='arrow',dashed=False):
    d.arrow(f'M{a} {y} H{b}',label,(a+b)/2,y-13,kind=kind,dashed=dashed)
message(125,405,155,'Confirm same session')
message(405,655,260,'Lock session / read')
message(655,405,330,'Step or saved outcome',kind='return',dashed=True)
message(405,655,400,'Lock caller account')
message(405,655,465,'Deduct + save receipt')
message(405,655,530,'Save completed state')
message(655,405,595,'COMMIT',kind='return')
message(405,655,650,'Re-lock / read latest')
message(405,900,725,'Write latest session mirror after commit')
message(900,405,790,'Success or unavailable',kind='return',dashed=True)
message(405,125,860,'END with the stored receipt',kind='return')
d.text(500,935,['Retry: a completed checkpoint returns its existing outcome.','No second deduction; Redis failure does not erase the committed receipt.'],22)
d.save('purchase-sequence')

# Conceptual lifecycle; expired is a logical condition, not a separate Java enum.
d=Diagram(900)
d.box(295,35,410,95,'New interaction','Fresh session UUID')
d.box(260,245,480,150,'Active session','Menus and pending purchase\nCaller remains locked\n00 clears purchase and returns Main')
d.arrow('M500 130 V245','Empty text + known caller',705,190)
d.box(35,565,430,115,'Completed','Exit, balance, purchase or Cancel')
d.box(565,565,400,115,'Expired','120 seconds idle by default')
d.arrow('M370 395 V490 H250 V565','END or explicit Cancel',230,475)
d.arrow('M630 395 V490 H765 V565','Configurable inactivity TTL',770,475)
d.box(295,755,410,80,'Retained terminal response')
d.arrow('M250 680 V720 H430 V755')
d.arrow('M765 680 V720 H570 V755')
d.text(500,704,'Default checkpoint retention: 24 hours',21)
d.text(500,880,'Start a new interaction with a new UUID; 00 does not end the session.',21)
d.save('session-lifecycle')

# Planned operator integration is visibly separate from the current demo path.
d=Diagram(1060)
d.text(30,29,'Solid: implemented components',21,anchor='start')
d.text(530,29,'Dashed: proposed operator interfaces',21,anchor='start',color=PURPLE)
d.box(40,85,360,105,'Browser demonstration','Existing phone UI')
d.box(40,285,360,105,'Next.js proxy','Same origin browser access')
d.arrow('M220 190 V285','HTTP',300,245,both=True)
d.box(600,85,360,105,'Subscriber handset','Live dialler access',future=True)
d.box(600,285,360,105,'MTN or aggregator','USSD gateway',future=True)
d.arrow('M780 190 V285','Provisioned\nshortcode',900,225,dashed=True,kind='future',both=True)
d.box(600,495,360,110,'Callback adapter','Verify identity and map payloads',future=True)
d.arrow('M780 390 V495','Secured HTTPS\ncallback',900,430,dashed=True,kind='future',both=True)
d.box(235,735,475,110,'Spring Boot engine','Current menus + simulated purchases')
d.arrow('M220 390 V680 H350 V735',both=True)
d.arrow('M780 605 V680 H595 V735','Agreed callback contract',550,659,dashed=True,kind='future',both=True)
d.box(765,715,215,155,'Operator\ncharging','Airtime fulfilment\nFuture integration',future=True)
d.arrow('M710 790 H765',dashed=True,kind='future',both=True)
d.box(235,925,475,95,'PostgreSQL and Redis','Existing durable data and session mirror')
d.arrow('M470 845 V925','Existing data services',635,892,both=True)
d.text(500,1050,'Gateway, callback security and real charging interfaces are not provisioned in this prototype.',21)
d.save('operator-integration')
# Tool families are a capability map, not request-order arrows.
d=Diagram(915)
families=[
 ('Customer\nexperience',['Next.js  |  React  |  TypeScript'],'Phone interface, caller selection and account visibility.'),
 ('Service\nengine',['Java  |  Spring Boot','Spring Data JPA  |  JDBC'],'Menus, validation and transactional purchase processing.'),
 ('Data and\nrecovery',['PostgreSQL  |  Redis  |  Flyway','Spring Data Redis'],'Durable records, session mirrors and migrations.'),
 ('Quality and\nevidence',['JUnit  |  Mockito  |  Playwright','Chrome  |  k6'],'Functional, failure, browser and performance checks.'),
 ('Build and\ndelivery',['Docker Compose  |  Maven  |  Node.js','npm  |  GitHub Actions'],'Repeatable environments, packaging and CI configuration.'),
 ('Operations',['Actuator  |  SLF4J','PowerShell  |  Python'],'Health checks, diagnostic logs and verification helpers.'),
]
for i,(category,tools,purpose) in enumerate(families):
    y=25+i*147
    d.parts.append(f'<circle cx="35" cy="{y+30}" r="17" fill="{NAVY}"/>')
    d.text(35,y+36,str(i+1),18,color='white',bold=True)
    d.text(77,y+36,category,23,anchor='start',bold=True)
    d.text(345,y+36,tools,25,anchor='start',bold=True)
    d.text(345,y+104,purpose,20,anchor='start',color=MUTED)
    if i<5:d.parts.append(f'<path d="M77 {y+132} H970" stroke="#D9E2E7" stroke-width="2"/>')
d.save('technology-map')
print('Created architecture figures and technology map in',OUT)

# Customer menu map. Shared rules below avoid a tangle of return arrows.
d=Diagram(1000)
d.box(335,15,330,65,'Start session')
d.box(335,125,330,70,'Main menu')
d.arrow('M500 80 V125')
d.box(30,280,255,85,'Balance','2  |  END')
d.box(370,280,290,85,'Choose recipient','1  |  Buy airtime')
d.box(745,280,225,85,'Help','3  |  00 Main / 0 Exit')
d.arrow('M400 195 V235 H157 V280')
d.arrow('M515 195 V280')
d.arrow('M600 195 V235 H857 V280')
d.text(500,225,'0 Exit returns Goodbye and END',20)
d.box(55,440,340,80,'Use caller number','1  |  For myself')
d.box(580,440,365,80,'Enter recipient number','2  |  For another number')
d.arrow('M440 365 V400 H225 V440')
d.arrow('M590 365 V400 H762 V440')
d.box(335,590,330,80,'Enter amount in XAF')
d.arrow('M225 520 V555 H420 V590')
d.arrow('M762 520 V555 H580 V590','Valid number',800,560)
d.box(335,730,330,80,'Confirmation','Recipient and amount')
d.arrow('M500 670 V730','Valid amount',655,710)
d.box(20,885,290,80,'Purchase cancelled','2  |  END')
d.box(365,885,290,80,'Receipt and balance','1  |  Success / END')
d.box(710,885,270,80,'Insufficient funds','1  |  Failure / END')
d.arrow('M395 810 V850 H165 V885')
d.arrow('M500 810 V885')
d.arrow('M600 810 V850 H845 V885')
d.save('menu-map')

