// Run with Node 24 from the project root. No third-party dependencies.
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname } from 'node:path';
import { deflateSync, crc32 } from 'node:zlib';

const minerals = [
  ["quartzite","Кварцит","silicon","Кремний","c7dfed",-20,100,8,8],
  ["bauxite","Боксит","aluminium_ingot","Алюминиевый слиток","d57745",0,120,7,8],
  ["cassiterite","Касситерит","tin_ingot","Оловянный слиток","b2ced4",-40,64,7,6],
  ["galena","Галенит","lead_ingot","Свинцовый слиток","898bc4",-60,32,5,6],
  ["sphalerite","Сфалерит","zinc_ingot","Цинковый слиток","bab761",-38,72,5,6],
  ["pentlandite","Пентландит","nickel_ingot","Никелевый слиток","c5a874",-56,28,5,5],
  ["silver","Серебро","silver_ingot","Серебряный слиток","ddf8ff",-62,12,4,4],
  ["cobaltite","Кобальтин","cobalt_ingot","Кобальтовый слиток","527bdb",-62,0,4,4],
  ["wolframite","Вольфрамит","tungsten_ingot","Вольфрамовый слиток","79688c",-63,-12,4,4],
  ["graphite","Графит","graphite_powder","Графитовый порошок","484b56",-30,84,6,7],
  ["sulfur","Сера","sulfur_powder","Порошок серы","ffdb37",-42,80,5,6],
  ["spodumene","Сподумен","lithium_carbonate","Карбонат лития","ec9eb2",-62,18,5,5],
  ["ilmenite","Ильменит","titanium_ingot","Титановый слиток","817da3",-60,30,5,5]
];
const devices = {
  "generator": "Твердотопливный генератор",
  "thermal_generator": "Тепловой генератор",
  "solar_panel": "Солнечная панель",
  "battery_bank": "Аккумуляторный блок",
  "crusher": "Дробилка",
  "electric_furnace": "Электропечь",
  "wafer_cutter": "Станок резки пластин",
  "electronics_assembler": "Сборщик электроники",
  "board_tester": "Стенд проверки плат",
  "junction": "Распределительная коробка",
  "wire_clip": "Кабельный изолятор",
  "disconnect": "Рубильник",
  "industrial_lamp": "Промышленный светильник",
  "grid_port": "Буферный накопитель",
  "graph_plotter": "Графопостроитель",
  "ground_rod": "Заземляющий электрод",
  "grid_transformer": "Сетевой трансформатор",
  "analog_board_socket": "Держатель аналоговой платы",
  "creative_voltage_source": "Творческий источник напряжения",
  "contactor":"Контактор",
  "signal_relay":"Управляемое реле",
  "circuit_breaker":"Автоматический выключатель 8 А",
  "ammeter":"Амперметр",
  "voltmeter":"Вольтметр",
  "wattmeter":"Ваттметр"
};
const parts = {
  "copper_wire": "Медная проволока",
  "insulated_cable": "Медный кабель · ПВХ · 1,5 мм²",
  "solder": "Припой",
  "brass_ingot": "Латунный слиток",
  "nichrome": "Нихром",
  "coil": "Медная катушка",
  "resistor": "Резистор",
  "capacitor": "Конденсатор",
  "diode": "Диод",
  "transistor": "Транзистор",
  "silicon_wafer": "Кремниевая пластина",
  "circuit_board": "Печатная плата",
  "control_board": "Плата управления",
  "relay": "Электромагнитное реле",
  "fuse": "Плавкий предохранитель",
  "solar_cell": "Фотоэлемент",
  "battery_cell": "Литиевый элемент питания",
  "electric_motor": "Электродвигатель",
  "filament": "Нить накаливания",
  "ceramic_insulator": "Керамический изолятор",
  "overhead_tool": "Монтажная катушка ВЛ",
  "surface_tool": "Кабелеукладчик",
  "wire_cutters": "Кабелерез",
  "meter": "Мультиметр",
  "light_cable":"Медный провод · эмаль · 0,5 мм²",
  "heavy_cable":"Силовой медный кабель · резина · 6 мм²",
  "aluminium_cable":"Алюминиевый кабель · ПВХ · 2,5 мм²",
  "brass_cable":"Латунный провод · эмаль · 1 мм²",
  "nichrome_cable":"Нихромовый провод · керамика · 1 мм²",
  "logic_board":"Программируемая плата",
  "etching_batch":"Набор для травления плат",
  "diode_batch":"Набор для сборки диодов",
  "transistor_batch":"Набор для сборки транзисторов",
  "pcb_mounting_batch":"Набор для монтажа плат",
  "unverified_control_board":"Непроверенная плата управления",
  "analog_board":"Аналоговая плата"
};
const root = 'src/main/resources/', data = 'data/silentwars/', assets = 'assets/silentwars/';
const id = s => 'silentwars:' + s;
const title = s => s.split('_').map(w => w[0].toUpperCase() + w.slice(1)).join(' ');
function write(file, content) {
  mkdirSync(dirname(root + file), { recursive: true });
  writeFileSync(root + file, content);
}
const json = (path, obj) => write(path + '.json', JSON.stringify(obj, null, 2) + '\n');
const translations = {};
function name(key, ru, en) { translations[key] = [ru, en]; }

// Small deterministic palette sprites with a one-pixel outline.
const uint = n => { const b = Buffer.alloc(4); b.writeUInt32BE(n); return b; };
function chunk(type, body) {
  const buf = Buffer.concat([Buffer.from(type), body]);
  return Buffer.concat([uint(body.length), buf, uint(crc32(buf))]);
}
function texture(path, draw) {
  const pixels = Buffer.alloc(16 * 65);
  const pixel = (x, y, color, shade = 0) => {
    if (x < 0 || y < 0 || x > 15 || y > 15) return;
    const i = y * 65 + 1 + x * 4;
    for (let c=0; c<3; c++) pixels[i+c] = Math.min(255, Math.max(0, ((parseInt(color,16) >> (16-c*8)) & 255) + shade));
    pixels[i+3] = 255;
  };
  const fill = (x,y,w,h,c,s) => {
    for(let r=y;r<y+h;r++) for(let col=x;col<x+w;col++) pixel(col,r,c,s);
  };
  draw(pixel, fill);
  write(assets+'textures/'+path+'.png', Buffer.concat([
    Buffer.from('89504e470d0a1a0a','hex'),
    chunk('IHDR',Buffer.concat([uint(16),uint(16),Buffer.from([8,6,0,0,0])])),
    chunk('IDAT',deflateSync(pixels)),chunk('IEND',Buffer.alloc(0))
  ]));
}
const ink = '19222f', steel = '93a8b5', copper = 'db7842', gold = 'f0b749', mint = '54e2c4';
function sprite(key,color,kind) {
  texture('item/'+key,(p,f)=>{
    const box = (x,y,w,h,c) => {
      f(x,y,w,h,ink); f(x+1,y+1,w-2,h-2,c,-29); f(x+1,y+1,w-3,h-3,c); f(x+1,y+1,w-3,1,c,47);
    };
    const rock = (x,y,r) => {
      for(let j=-r;j<=r;j++) for(let i=-r;i<=r;i++){
        let d=Math.max(Math.abs(i),Math.abs(j),Math.round((Math.abs(i)+Math.abs(j))*0.69));
        if(d<=r) p(x+i,y+j,d===r?ink:color,d===r?0:Math.round(-45*(i+j)/r)+((i*j+8)%4)*8-10);
      }
    };
    if(kind==='raw'){rock(6,7,5);rock(10,10,4);rock(11,5,3);}
    else if(kind==='crushed'){rock(5,10,3);rock(10,10,3);rock(8,6,3);rock(13,6,1);rock(3,5,1);}
    else if(kind==='powder'){
      for(let j=0;j<9;j++){const w=Math.min(7,j+1); f(8-w,5+j,w*2,1,ink);f(9-w,5+j,w*2-2,1,color,19-j*5);}
      f(2,14,12,1,ink);p(6,9,color,70);p(10,11,color,45);
    } else if(kind==='ingot'){
      for(let y=0;y<9;y++){
        let x=Math.max(1,6-y); f(x,4+y,10,1,ink); if(y>0&&y<8) f(x+1,4+y,8,1,color,y<5?30-y*8:-40);
      }
      f(6,5,7,1,color,65);f(2,9,8,1,color,64);f(9,10,1,2,color,15);
    } else if(kind==='spool'){
      box(4,2,8,12,color);
      for(let j=5;j<=11;j+=2) f(5,j,6,1,color,-49);
      box(2,1,12,4,steel);box(2,11,12,4,steel);
      if(key.endsWith('tool')){f(11,6,4,3,ink);f(13,7,2,6,gold);}
    } else if(kind==='board'){
      box(1,2,14,12,color);for(let i=3;i<13;i+=3){f(i,1,1,3,gold);f(i,12,1,3,gold);}
      f(3,5,8,1,mint);f(10,5,1,6,mint);f(4,9,5,1,gold);
      if(key==='control_board'){box(4,4,7,7,'384050');p(6,6,gold);}
    } else if(kind==='disk'){
      rock(8,7,6); f(4,5,8,1,'98d9ed');f(6,3,1,9,'98d9ed');f(4,9,8,1,'7090ca');f(10,3,1,9,'7090ca');
    } else if(key==='wire_cutters'){
      for(let i=0;i<12;i++){f(1+i,2+i,3,2,i<6?steel:copper);f(12-i,2+i,3,2,i<6?steel:copper);}box(6,6,4,4,gold);
    } else if(key==='meter'){
      box(3,1,10,14,gold);f(5,3,6,4,ink);f(6,5,4,1,mint);rock(8,10,2);
    } else if(['resistor','diode','fuse','filament','solder','nichrome'].includes(key)){
      f(0,7,16,2,steel);box(3,5,10,6,color);f(5,6,1,4,copper);f(9,6,2,4,key==='diode'?steel:ink);
    } else {
      for(let i=4;i<=12;i+=4) f(i,8,1,7,steel);
      box(2,2,12,9,color);f(4,5,6,1,ink);f(4,7,3,1,gold);
      if(key==='battery_cell')f(6,0,4,2,steel);
    }
  });
}
function item(key,ru,color,kind) {
  name('item.silentwars.'+key,ru,title(key));
  json(assets+'items/'+key,{model:{type:'minecraft:model',model:id('item/'+key)}});
  json(assets+'models/item/'+key,{parent:'minecraft:item/generated',textures:{layer0:id('item/'+key)}});
  sprite(key,color,kind);
}
const pickaxe=[], iron=[], features=[];
function block(key,ru,model,variants,loot) {
  name('block.silentwars.'+key,ru,title(key));
  pickaxe.push(id(key));
  json(assets+'blockstates/'+key,{variants});
  json(assets+'items/'+key,{model:{type:'minecraft:model',model:id('block/'+key)}});
  json(assets+'models/block/'+key,model);
  json(data+'loot_table/blocks/'+key,{type:'minecraft:block',pools:[loot || {
    rolls:1,condition:{type:'minecraft:survives_explosion'},entries:[{type:'minecraft:item',name:id(key)}]
  }]});
}
for(const [key,ru,product,productRu,color,low,high,tries,size] of minerals) {
  const ore=key+'_ore',raw='raw_'+key, crushed='crushed_'+key;
  item(raw,ru+' · необработанное сырьё',color,'raw');
  item(crushed,ru+' · концентрат',color,'crushed');
  const metal = ({bauxite:'ccd6de',spodumene:'ebedef',ilmenite:'a6a3cf',pentlandite:'d2bd96',sphalerite:'acbfbd',quartzite:'78748e'})[key] || color;
  item(product,productRu,metal,product.endsWith('_ingot')?'ingot':product==='silicon'?'raw':'powder');
  const targets=[];
  for(const base of ['stone','deepslate']) {
    const deep=base==='deepslate', k=(deep?'deepslate_':'')+ore;
    iron.push(id(k));
    texture('block/'+k,(p,f)=>{
      for(let y=0;y<16;y++) for(let x=0;x<16;x++)
        p(x,y,deep?'464551':'84848a',((x*17+y*31+x*y*5)%27)-13+(deep&&y%4===3?-15:0));
      for(let [x,y] of [[2,3],[8,2],[12,6],[5,8],[10,12],[2,13]]){
        x+=key.length%3-1;y+=(key.charCodeAt(0)+x)%3-1;
        f(x-1,y,3,2,color,-63);f(x,y-1,2,2,color,10);p(x,y-1,color,49);p(x-1,y,color,-8);
      }
    });
    block(k,(deep?'Глубинная руда · ':'Руда · ')+ru,{parent:'minecraft:block/cube_all',textures:{all:id('block/'+k)}},
      {'':{model:id('block/'+k)}},{rolls:1,entries:[{type:'minecraft:alternatives',children:[
        {type:'minecraft:item',condition:'minecraft:tool/can_silk_touch',name:id(k)},
        {type:'minecraft:item',name:id(raw),modifier:[{type:'minecraft:apply_bonus',enchantment:'minecraft:fortune',formula:'minecraft:ore_drops'},{type:'minecraft:explosion_decay'}]}
      ]}]});
    targets.push({state:id(k),target:{predicate_type:'minecraft:tag_match',tag:'minecraft:'+base+'_ore_replaceables'}});
  }
  json(data+'worldgen/feature/'+ore,{type:'minecraft:ore',size,discard_chance_on_air_exposure:0.12,targets});
  json(data+'worldgen/placed_feature/'+ore,{feature:id(ore),placement:[
    {type:'minecraft:count',count:tries},{type:'minecraft:in_square'},
    {type:'minecraft:height_range',height:{type:'minecraft:trapezoid',min_inclusive:{absolute:low},max_inclusive:{absolute:high}}},
    {type:'minecraft:biome'}]});
  features.push(id(ore));
  for(const type of ['smelting','blasting']){
    json(data+'recipe/'+product+'_from_'+type,{type:'minecraft:'+type,ingredient:[raw,crushed,ore,'deepslate_'+ore].map(id),
      cookingtime:type==='smelting'?200:100,experience:0.45,result:{id:id(product)}});
  }
}
json(data+'neoforge/biome_modifier/industrial_ores',{type:'neoforge:add_features',biomes:'#minecraft:is_overworld',features,step:'underground_ores'});


const palette=[copper,'43495a','a7a4b3','d6aa58','d5b9ae','e68037','daab79','3c7fd7','677183','414b5a','454488','308064','20534d','76679a','d5e6e7','263878','66b180','4f878d','bab9c6','f2ead3','324e64','d96638',steel,gold,'c98a48','98443e','748fa8','b49947','866083','197454','a66844','3c5d83','4f7577','8e794a','938446','47816d'];
Object.entries(parts).forEach(([key,ru],i)=>{
  let kind=key.endsWith('_cable')||['copper_wire','insulated_cable','coil','overhead_tool','surface_tool'].includes(key)?'spool':
    key.endsWith('board')?'board':key.endsWith('ingot')?'ingot':key==='silicon_wafer'||key==='solar_cell'?'disk':'part';
  item(key,ru,palette[i],kind);
});
function tile(key,c) {
  texture('block/'+key,(p,f)=>{
    f(0,0,16,16,c);
    for(let j=0;j<16;j++)for(let i=0;i<16;i++) p(i,j,c,((i*3+j*17+i*j)%9)-4);
  });
}
tile('cable_jacket','ebeff8');
tile('wire_rubber','ece7df');
tile('industrial_frame','45453f');
tile('brass_terminal','a68249');
tile('porcelain','c2b697');
const allFaces=['north','south','east','west','up','down'];
const box=(from,to,texture,overrides={})=>({from,to,faces:Object.fromEntries(allFaces.map(dir=>
  [dir,{texture:'#'+(overrides[dir]||texture),uv:[0,0,16,16]}]))});
const baseTextures={particle:id('block/industrial_frame'),frame:id('block/industrial_frame'),brass:id('block/brass_terminal'),ceramic:id('block/porcelain')};
// The same boxes drive the block models, interaction shapes and terminal positions.
texture('block/station_plate',(p,f)=>{
  f(0,0,16,16,'4b5360');f(1,1,15,15,'737e88');f(1,1,14,14,'929da4');
  for(let x=1;x<15;x++)for(let y=1;y<15;y++)p(x,y,'929da4',((x*17+y*13+x*y)%9)-4);
  for(let x of [2,13])for(let y of [2,13]){p(x,y,'49525e');p(x+1,y,'b3bbc1');}
});
baseTextures.foundation=id('block/station_plate');
const hardware = {
 "grid_cooling_fan": ["Вентилятор охлаждения","electric_motor iron_ingot aluminium_ingot redstone"],
 "generator_combustor": ["Топка теплового генератора","electric_furnace copper_ingot iron_ingot ceramic_insulator"],
 "generator_alternator": ["Альтернатор теплового генератора","electric_motor coil copper_ingot steel_beam"],
 "generator_radiator": ["Радиатор теплового генератора","aluminium_ingot aluminium_ingot copper_ingot steel_beam"],
 "post_insulator": [
  "Опорный изолятор",
  "ceramic_insulator iron_ingot brass_ingot"
 ],
 "line_insulator": [
  "Линейный изолятор",
  "post_insulator ceramic_insulator copper_ingot"
 ],
 "hanging_insulator": [
  "Подвесной изолятор",
  "line_insulator iron_nugget"
 ],
 "wall_insulator": [
  "Настенный изолятор",
  "wire_clip iron_ingot"
 ],
 "feedthrough": [
  "Проходной изолятор",
  "ceramic_insulator copper_ingot ceramic_insulator"
 ],
 "cable_clamp": [
  "Кабельный зажим",
  "iron_nugget brass_ingot"
 ],
 "terminal_strip": [
  "Клеммная колодка",
  "ceramic_insulator copper_wire copper_wire iron_ingot"
 ],
 "triple_switch": [
  "Трёхполюсный рубильник",
  "terminal_strip disconnect relay"
 ],
 "busbar": [
  "Распределительная шина",
  "copper_ingot copper_ingot post_insulator"
 ],
 "crossarm": [
  "Линейная траверса",
  "steel_beam line_insulator line_insulator line_insulator"
 ],
 "power_pole": [
  "Секция опоры ЛЭП",
  "iron_ingot iron_ingot stone"
 ],
 "steel_beam": [
  "Стальная балка",
  "iron_ingot iron_ingot iron_nugget"
 ],
 "lattice_column": [
  "Решётчатая стойка",
  "steel_beam iron_bars"
 ],
 "station_base": [
  "Фундамент подстанции",
  "stone stone iron_nugget"
 ],
 "station_fence": [
  "Ограждение подстанции",
  "iron_bars copper_nugget"
 ]
};
const frames = new Set(["power_pole","steel_beam","lattice_column","station_base","station_fence"]);
const layouts = {};
for (const [key,color] of Object.entries({winding:'925031', core:'302e27', steel:'77776c', glaze:'754834',rubber:'302e28',aluminium:'aca99a', boiler_shell:'655548',alternator_shell:'515d5c', radiator_fin:'889087'})) {
  tile(key,color);
  baseTextures[key]=id('block/'+key);
}
function assembly(key,on=false) {
  const elements=[], pins=[];
  const add=(t,x,y,z,X,Y,Z)=>elements.push(box([x,y,z],[X,Y,Z],t));
  const rail=(y,z)=>add('steel',0,y,z,16,y+1,z+1);
  const pin=(x,y,z)=>pins.push([x,y,z]);
  const pillar=(x,z,y=0,h=16)=>add('frame',x,y,z,x+2,h,z+2);
  const post=(x,z,bottom,top,r=2)=>{
    add('core',x-r,bottom,z-r,x+r,bottom+1,z+r);
    add('glaze',x-1,bottom+1,z-1,x+1,top-1,z+1);
    for(let y=bottom+2;y<=top-3;y+=2) add('glaze',x-r,y,z-r,x+r,y+1,z+r);
    add('steel',x-1,top-1,z-1,x+1,top,z+1);
  };
  if(key==='grid_cooling_fan'){
    add('frame',1,0,2,15,2,14);
    add('steel',0,2,3,16,4,13);
    for(const x of [1,13])add('frame',x,4,3,x+2,15,13);
    add('frame',1,14,3,15,16,13);
    add('core',5,5,7,11,13,11);
    add('aluminium',3,8,4,13,10,5);
    add('aluminium',7,4,4,9,14,5);
    add('winding',6,7,3,10,11,4);
  }else if(key.startsWith('generator_')){
    if(key==='generator_radiator'){
      add('steel',2,0,2,14,2,14);
      add('winding',4,0,5,12,6,11);
      for(const x of [2,5,8,11,14])add('radiator_fin',x-1,3,2,x,13,14);
      add('alternator_shell',.5,12,1,15.5,14,15);
      add('winding',2,4,1,14,6,3);
      add('winding',2,10,13,14,12,15);
    }else{
      add('frame',.5,0,0,15.5,2,16);
      for(const z of [0,14])add('steel',4,4,z,12,10,z+2);
      if(key==='generator_combustor'){
        add('boiler_shell',1,2,2,15,13,14);
        add('core',2,3,1.5,14,11,2.5);
        add('winding',4,5,1.25,12,8,2);
        for(const z of [2.5,12.5])add('steel',.5,10,z,15.5,13.5,z+1);
        add('ceramic',5,13,5,11,14,11);
        add('steel',5.5,14,5.5,10.5,16,10.5);
      }else{
        add('alternator_shell',2,3,2,14,13,14);
        for(const x of [1,13])for(const z of [3,6,9,12])
          add('radiator_fin',x,4,z,x+2,11,z+1);
        add('steel',4,13,4,12,16,12);
        add('winding',5,15,5,11,16,11);
      }
    }
  }else if(key==='station_base'){
    add('frame',0,0,0,16,15,16);
    add('steel',0,15,0,16,16,16);
    for(const face of ['up','north','south','west','east'])elements.at(-1).faces[face].texture='#foundation';
  }else if(key==='station_fence'){
    pillar(0,7);
    for(let y of [1,7,14])rail(y,7);
    for(let x=3;x<16;x+=3)add('steel',x,2,7.25,x+.5,14,7.75);
  }else if(key==='power_pole'){
    add('steel',5,0,5,11,16,11);
    for(let y of [0,14])add('frame',4,y,4,12,y+2,12);
    for(let y of [3,7,11])add('core',7,y,4.9,9,y+1,5);
  }else if(key==='lattice_column'){
    for(let x of [2,12])for(let z of [2,12])pillar(x,z);
    for(let y of [0,7,15]){
      for(let z of [2,13])add('steel',2,y,z,14,y+1,z+1);
      for(let x of [2,13])add('steel',x,y,3,x+1,y+1,13);
    }
    for(let i=0;i<8;i++){
      let x=4+i,y=1+i*1.75;
      for(let z of [2,13])add('frame',x,y,z,x+1,y+1.75,z+1);
      for(let z of [2,13])add('frame',z,y,11-i,z+1,y+1.75,12-i);
    }
  }else if(key==='steel_beam'||key==='crossarm'){
    for(let y of [0,4])add('steel',0,y,5,16,y+1,11);
    add('frame',0,1,7,16,4,9);
    if(key==='crossarm')for(let x of [3,8,13]){
      post(x,8,5,14);
      add('steel',x-1,14,5,x+1,15,11);
      for(let z of [5.5,10.5]){
        add('brass',x-.75,15,z-.5,x+.75,16,z+.5);
        pin(x,15.5,z);
      }
    }
  }else if(key==='post_insulator'||key==='line_insulator'||key==='hanging_insulator'){
    const h=key==='post_insulator'?10:16;
    post(8,8,0,h-1,3);
    add('steel',5,h-1,7,11,h,9);
    for(let x of [6,10])pin(x,h-.5,8);
    if(key==='hanging_insulator'){
      for(const e of elements)[e.from[1],e.to[1]]=[16-e.to[1],16-e.from[1]];
      for(const p of pins)p[1]=16-p[1];
    }
  }else if(key==='feedthrough'||key==='wall_insulator'){
    add('frame',3,3,7,13,13,key==='feedthrough'?9:16);
    add('glaze',6,6,1,10,10,key==='feedthrough'?15:7);
    for(let z of key==='feedthrough'?[2,4,6,9,11,13]:[2,4,6])add('glaze',5,5,z,11,11,z+1);
    if(key==='feedthrough'){
      for(let z of [0,15]){
        add('brass',7,7,z,9,9,z+1);pin(8,8,z+.5);
      }
    }else{
      add('brass',5,7,0,11,9,1);pin(6,8,.5);pin(10,8,.5);
    }
  }else if(key==='cable_clamp'){
    add('steel',4,0,5,12,1,11);add('core',6,1,5,10,3,11);
    add('steel',5,1,7,11,4,9);pin(8,2,5.5);pin(8,2,10.5);
  }else if(key==='busbar'){
    for(let x of [3,13])post(x,8,0,9);
    add('winding',0,9,5,16,11,11);
    for(let x of [2,6,10,14])for(let z of [6,10]){
      add('brass',x-1,11,z-1,x+1,12,z+1);pin(x,11.5,z);
    }
  }else{
    add('frame',0,0,0,16,2,16);
    for(let x of [3,8,13]){
      add('ceramic',x-2,2,1,x+2,4,15);
      for(let z of [3,13]){add('brass',x-1,4,z-1,x+1,6,z+1);pin(x,5.5,z);}
      if(key==='terminal_strip'||on)add('winding',x-.75,4,4,x+.75,5,12);
      else for(let j=0;j<8;j++)add('winding',x-.75,4+j,11-j,x+.75,5.5+j,12-j);
    }
    if(key==='triple_switch')add('core',1,on?5:12,4,15,on?6:13,6);
  }
  layouts[on?key+'_on':key]={elements,pins};
  return {parent:'minecraft:block/block',textures:baseTextures,elements};
}
for(const [key,[ru]] of Object.entries(hardware)){
  const variants={};
  for(const [i,dir] of ['north','east','south','west'].entries()){
    for(const on of key==='triple_switch'?[false,true]:[false]){
      const model=key+(on?'_on':'');
      variants['facing='+dir+(key==='triple_switch'?',lit='+on:'')]={model:id('block/'+model),y:90*i};
    }
  }
  block(key,ru,assembly(key),variants);
  if(key==='triple_switch')json(assets+'models/block/'+key+'_on',assembly(key,true));
}
// Enamelled castings, phenolic terminal blocks and brushed metal.
const finishes={
  generator:'635e45',solar_panel:'5b615b',battery_bank:'4a5142',crusher:'84603c',
  electric_furnace:'68564b',wafer_cutter:'848b80',junction:'646553',disconnect:'6c604d',
  graph_plotter:'6e7163',creative_voltage_source:'434951',electronics_assembler:'5a6665',board_tester:'746b57',ground_rod:'796c58',grid_transformer:'59625d',analog_board_socket:'5f6956',thermal_generator:'535b56',industrial_lamp:'6b6659',grid_port:'4c635a',contactor:'575c4d',signal_relay:'746c59',
  circuit_breaker:'877f69',ammeter:'444c48',voltmeter:'524f46',wattmeter:'46544e'
};
const enamel='b4aa88',black='262622',oxide='824c30',nickel='9b9b8f';
function metal(p,f,c){
  for(let y=0;y<16;y++)for(let x=0;x<16;x++){
    const n=(x*31+y*7+x*y*17)%13-6;
    p(x,y,c,n+((x===0||y===0)?24:(x===15||y===15)?-32:0));
    if(n===-6&&(x===1||y===14))p(x,y,nickel,-30);
  }
}
for(const [key,c] of Object.entries({bakelite:'362f27',cast_iron:'484843',aged_copper:'996140',ivory:'cec3a5',zinc:'898a80',boot:'242423'})){
  texture('block/'+key,(p,f)=>metal(p,f,c));
  baseTextures[key]=id('block/'+key);
}
function panel(key,draw){
  texture('block/'+key,draw);
  baseTextures[key]=id('block/'+key);
}
panel('lug_screw',(p,f)=>{
  metal(p,f,'ad8954');f(2,2,12,12,black);f(3,3,10,10,'d3bb86');f(4,4,8,8,'9a8058');
  for(let i=3;i<13;i++){f(i,i,2,1,black);p(i,i+1,enamel);}
});
panel('heat_sink',(p,f)=>{
  metal(p,f,'585750');for(let i=1;i<15;i+=3){f(i,1,2,14,black);f(i+2,1,1,14,nickel);}
});
panel('warning_band',(p,f)=>{
  for(let x=0;x<16;x++)for(let y=0;y<16;y++)p(x,y,(x+y)%8<4?'c49442':black,(x*y)%9-4);
});
panel('data_plate',(p,f)=>{
  metal(p,f,'aaa48f');for(let y of [3,5,9,11,13])f(2,y,y===5?9:12,1,black);
  f(2,7,4,1,oxide);f(7,7,6,1,oxide);
});
panel('vent_louvres',(p,f)=>{
  metal(p,f,'494b44');for(let y=2;y<=13;y+=3){f(1,y,14,1,'191a17');f(1,y+1,14,1,'828378');}
});
panel('photovoltaic',(p,f)=>{
  f(0,0,16,16,'999b90');
  for(let x=0;x<16;x+=4)for(let y=0;y<16;y+=4){
    f(x,y,3,3,'202a39');f(x,y,3,1,'354458');p(x+1,y+1,'526174');
  }
});
const meters=['ammeter','voltmeter','wattmeter'];
const controls=['contactor','signal_relay','disconnect','circuit_breaker'];
function paintDevice(key,on,finish,k){
  texture('block/'+k,(p,f)=>{
    metal(p,f,finish);
    for(const x of [1,14])for(const y of [1,14]){p(x,y,black);p(x,y-1,nickel);}
    if(meters.includes(key)){
      f(2,2,12,12,black);f(3,3,10,10,on?'efe1b7':'c4b896');
      for(let x=3;x<=12;x+=2)f(x,x===3||x===11?5:4,1,2,x>9?oxide:black);
      for(let i=0;i<6;i++)p(8+Math.round(i*(on?.57:-.75)),10-i,'852e20');
      f(7,10,3,2,black);
    }else if(key==='electric_furnace'||key==='generator'){
      f(2,3,12,10,black);f(3,4,10,7,on?'be5627':'322e29');
      for(let x=3;x<13;x++){let h=(x*7)%4+1;f(x,11-h,1,h,on?'ffb442':'504035');}
      for(let x=4;x<13;x+=3)f(x,4,1,7,black);
    }else if(key==='industrial_lamp'){
      f(1,1,14,14,on?'ffdb89':'978967');f(3,2,10,12,on?'fff5c5':'c6b78e');
      for(let x=4;x<13;x+=3)f(x,2,1,12,on?'fffadc':'a99b75');
    }else{
      f(2,3,12,4,black);f(3,4,10,2,on?'85936a':'423e34');
      if(on)for(let x of [4,6,9,11])p(x,4,'f2e4b2');
      f(2,9,5,4,'b9b29c');f(3,10,3,1,black);p(5,11,black);
      for(const x of [9,12]){f(x,9,2,3,black);f(x,9,2,2,x===9&&on?'c69238':'743b2f');}
    }
  });
  texture('block/'+k+'_top',(p,f)=>{
    metal(p,f,finish);
    for(const x of [1,14])for(const y of [1,14])p(x,y,'343531');
    for(let i=4;i<13;i+=2){f(i,3,1,10,finish,-42);f(i+1,3,1,10,finish,16);}
  });
}

function machine(key,on,k){
  const elements=[],pins=[];
  const add=(t,x,y,z,X,Y,Z,faces={})=>{
    if (!(x<X&&y<Y&&z<Z&&x>=0&&y>=0&&z>=0&&X<=16&&Y<=16&&Z<=16)) throw Error(key+' invalid bounds');
    elements.push(box([x,y,z],[X,Y,Z],t,faces));
  };
  const body=(x,y,z,X,Y,Z)=>add('paint',x,y,z,X,Y,Z,{up:'top',south:'vent_louvres'});
  const face=(x,y,z,X,Y,Z,t='face')=>add('cast_iron',x,y,z,X,Y,Z,{north:t});
  const coil=(x,z,y,h,r)=>{
    add('boot',x-r,y,z-r,x+r,h,z+r);
    for(let j=y+1;j<h-1;j+=1.25)add('aged_copper',x-r-.25,j,z-r-.25,x+r+.25,j+.875,z+r+.25);
    add('zinc',x-r,h-.5,z-r,x+r,h,z+r);
  };
  const switchgear=controls.includes(key),meter=meters.includes(key);
  const narrow=switchgear||meter||key==='graph_plotter'||key==='creative_voltage_source';
  const left=narrow?1:0,right=16-left,back=narrow?13:16;
  // A recessed cable bay. Contacts are horizontal, mounted in insulating collars.
  add('cast_iron',left,0,2,right,1,back);
  body(left+.25,1,3,right-.25,6,back-.5);
  add('bakelite',left+.25,1,2.5,right-.25,5.75,3);
  for(const x of [left+.25,right-1])add('zinc',x,1,1.5,x+.75,6,2.5);
  const lug=(x,y,insulator='ivory')=>{
    add('boot',x-1.75,y-1.75,2,x+1.75,y+1.75,2.5);
    add(insulator,x-1.375,y-1.375,1,x+1.375,y+1.375,2);
    add('brass',x-1,y-1,.25,x+1,y+1,1,{north:'lug_screw'});
    pins.push([x,y,.5]);
  };
  if(key==='junction'){
    for(const x of [6,2,14,10])lug(x,3.5);
  }else if(key==='ground_rod'){
    lug(8,3.5);
  }else if(key==='grid_transformer'){
    lug(5,3.5,'terminal_red');
    lug(11,3.5,'terminal_blue');
    lug(5,8.5,'terminal_red');
    lug(11,8.5,'terminal_blue');
  }else{
    lug(narrow?5:6,3.5,'terminal_red');
    lug(narrow?11:14,3.5,'terminal_blue');
    if(key==='wattmeter')lug(8,7);
  }
  if(key==='junction'){
    body(.25,6,3,15.75,11.5,15.5);
    add('bakelite',.25,6.25,2.5,15.75,10.75,3);
    for(const x of [6,2,14,10])lug(x,8.5);
    body(0,11.5,1.75,16,13,16);
    face(5,11.5,1.5,11,13,1.75,'data_plate');
  }else if(key==='ground_rod'){
    add('aged_copper',6.5,6,6.5,9.5,13,9.5);
    add('zinc',4,6,4,12,7,12);
    add('brass',6,12,6,10,13.5,10);
    add('aged_copper',3,5.5,7,13,6.5,9);
  }else if(key==='grid_transformer'){
    add('bakelite',1,6,2.5,15,11,3);
    add('cast_iron',1,11,1,15,12,15);
    for(const x of [4,12])coil(x,10,6,14,2.75);
    add('zinc',1,14,5,15,15,15,{up:'heat_sink'});
    add('paint',1,6,14,15,15,16);
  }else if(key==='analog_board_socket'){
    body(1,6,3,15,8,14);
    add('cast_iron',1,8,4,15,9,14);
    add('photovoltaic',3,9,5,13,9.5,13);
    for(const x of [1.5,13])add('zinc',x,9,4,x+1.5,10.5,14);
    face(3,6,2,13,8,3,'data_plate');
  }else if(key==='thermal_generator'){
    body(.5,6,3,15.5,13,14);
    add('cast_iron',3,4,14,13,10,16);
    face(2,7,2,13.5,12.5,3);
    face(3,6,2,12,7,3,'warning_band');
    add('zinc',1,13,3,15,14,15,{up:'heat_sink'});
    for(const x of [1,14])add('cast_iron',x,6,2,x+1,13,14);
  }else if(key==='generator'){
    body(.5,6,3,10.5,13.5,15);
    face(1.25,6.5,2,9.75,13,3);
    add('cast_iron',1,13.5,4,10,14.5,14,{up:'heat_sink'});
    coil(13,10,6,13,2.25);
    add('cast_iron',11,6,3,15,13.5,7,{north:'vent_louvres'});
    add('zinc',11.5,13.5,4,14,16,6.5,{up:'boot'});
    add('zinc',2,8,1.75,2.75,11,2);
    add('aged_copper',8,8,1.5,9,11.5,2);
  }else if(key==='graph_plotter'){
    body(1,6,2.5,15,11,13);
    face(3,7,1.75,13,9.5,2.5,'data_plate');
    add('cast_iron',1.5,11,2.5,14.5,11.75,13);
    add('bakelite',1.5,11.75,2.5,14.5,12.25,13,{up:'chart'});
    for(const x of [1.5,14])add('zinc',x,12.25,2.5,x+.5,12.75,13);
    add('zinc',2,12.25,2.5,14,12.75,3.25);
    add('cast_iron',2,12.25,12,14,13.5,13);
  }else if(key==='creative_voltage_source'){
    body(1,6,3,15,13.5,13);
    face(2,7,1.75,14,12.5,3);
    add('zinc',2,13.5,3,14,14.5,13,{up:'heat_sink'});
    for(const x of [1.5,13.5])add('cast_iron',x,6,2,x+1,14.5,13);
    face(6,7,1.5,10,9.5,1.75,'warning_band');
  }else if(key==='crusher'){
    body(0,6,3,16,10,15.5);
    face(1,6.5,2.5,6,9.75,3);
    face(7,7,2.5,15,9,3,'warning_band');
    for(let x of [1,8])add('heat_sink',x,10,5,x+6,12,14);
    for(let i=0;i<3;i++){
      let d=2-i,y=10+i*2;
      for(let x of [d,15-d])add('paint',x,y,3,x+1,y+2,16);
      for(let z of [3,15])add('cast_iron',d+1,y,z,15-d,y+2,z+1);
    }
    face(3,14,2.75,13,15.5,3,'warning_band');
  }else if(key==='electric_furnace'){
    body(.5,6,3,15.5,15,15.5);
    add('cast_iron',1,6.5,2,15,14.5,3);
    face(2,7,1.5,13,14,2);
    for(let y of [7,12])add('zinc',.75,y,1,2.5,y+1.25,2);
    add('bakelite',13,8,1,14.5,13,2);
    add('zinc',2,15,5,14,16,14,{up:'vent_louvres'});
  }else if(key==='electronics_assembler'){
    body(.5,6,3,15.5,9,15.5);
    add('zinc',3,9,4.5,13,9.5,13);
    add('photovoltaic',5,9.5,6,11,10,11);
    for(const x of [1,14])add('cast_iron',x,9,4,x+1,14,15);
    add('paint',1,14,4,15,15.5,15,{south:'vent_louvres'});
    add('zinc',3,12,8,13,13,9.5);
    add('cast_iron',6,11,7.5,10,13.5,10);
    add('brass',7.5,10.25,8,8.5,11,9);
    face(1,6.5,2.25,7,9,3);
    face(10,6.75,2,14.5,8.5,3,'warning_band');
  }else if(key==='board_tester'){
    body(.5,6,3,15.5,9,15.5);
    add('cast_iron',2,9,3,14,9.75,9.5,{up:'data_plate'});
    add('photovoltaic',4.5,9.75,4.5,11.5,10,8.5);
    for(const x of [3.5,11.75])add('brass',x,9.75,5.25,x+.75,10.5,8);
    body(1,9,10,15,14,15.5);
    face(2,10,9.25,14,13.75,10);
    add('zinc',1,14,10,15,14.75,15.5,{up:'vent_louvres'});
    face(2,6.75,2,14,8.5,3,'data_plate');
  }else if(key==='wafer_cutter'){
    body(.5,6,3,15.5,8,15.5);
    body(1,8,12,15,15,15);
    add('zinc',2,8,4,14,8.5,12);
    add('photovoltaic',5,8.5,5,11,8.875,11);
    for(let x of [1,14])add('zinc',x,8,4,x+1,14,12);
    body(1,14,3,15,16,12);
    add('cast_iron',5,12,6,11,14,10);
    add('zinc',7.5,9,7,8.5,12,9);
    face(11,8,2,15,12,4);
    face(1,6,2.75,10,7.5,3,'warning_band');
  }else if(key==='battery_bank'){
    for(let x of [.5,5.5,10.5]){
      add('bakelite',x,6,4,x+4.75,13.5,15);
      add('paint',x,13.5,3.75,x+4.75,14.5,15.25);
      for(let z of [6,12])add('zinc',x+1,14.5,z-1,x+3,15.5,z+1);
    }
    for(let z of [6,12])add('aged_copper',2,15.5,z-.5,13,16,z+.5);
    add('zinc',0,9,3.5,16,10.5,4);
    face(5,7.5,2.5,11,12,3.5);
  }else if(key==='solar_panel'){
    add('cast_iron',6,6,7,10,11,11);
    add('zinc',0,11,0,16,12,16);
    for(let x of [.5,8.25])for(let z of [.5,8.25])
      add('photovoltaic',x,12,z,x+7.25,12.5,z+7.25);
    face(5,6,3,11,8.5,7);
  }else if(key==='grid_port'){
    for(let x of [4,12])coil(x,10,6,14,3);
    body(1,14,4,15,15,15);
    face(5,7,2,11,12,5);
    for(let x of [1,13])add('zinc',x,6,3,x+2,14,5);
  }else if(key==='industrial_lamp'){
    add('cast_iron',5,6,6,11,8,12);
    add('face',2,8,4,14,15,14);
    for(let x of [1,5.5,9.5,14])add('cast_iron',x,8,3.5,x+1,15,14.5);
    add('zinc',.5,15,3,15.5,16,15);
    add('zinc',1,7,3,15,8,15);
  }else if(meter){
    body(1,6,3,15,15,13);
    face(1.5,6.25,1.5,14.5,14.75,3);
    face(6.5,6.5,1.25,9.5,9,1.5,'symbol');
    add('bakelite',1,15,1,15,15.75,13);
  }else if(key==='contactor'||key==='signal_relay'){
    body(1,6,9,15,14,13);
    for(let x of key==='contactor'?[4,11.5]:[4])coil(x,6,6,13,2.25);
    if(key==='signal_relay')face(8,6,3,14,13,9);
    add('zinc',1,13,3,15,14,9);
    for(let x of [3,7,11])add('aged_copper',x,14,5,x+1.5,15,10);
    face(6,10,2,9,13,4);
  }else{
    body(1,6,3,15,15,13);
    face(2,7,2.5,6,14,3);
    add('bakelite',7,7,2,14,14,3);
    for(let x of [8,12])add(key==='disconnect'?'aged_copper':'zinc',x,8,1.5,x+1,13,2);
    const y=on?11:8;
    add(key==='disconnect'?'bakelite':'oxide_red',7,y,.75,14,y+2,1.5);
  }
  const textures={...baseTextures,paint:id('block/'+key+'_paint'),face:id('block/'+k),top:id('block/'+k+'_top')};
  if(key==='graph_plotter')textures.chart=id('block/plotter_paper');
  if(meter)textures.symbol=id('block/'+key+'_symbol');
  layouts[k]={elements,pins};
  return {parent:'minecraft:block/block',textures,elements};
}

tile('oxide_red','873e2c');
baseTextures.oxide_red=id('block/oxide_red');
for(const [key,color] of [['terminal_red','934038'],['terminal_blue','345c81']]){
  texture('block/'+key,(p,f)=>metal(p,f,color));
  baseTextures[key]=id('block/'+key);
}
texture('block/plotter_paper',(p,f)=>{
  f(0,0,16,16,'ded3b3');
  for(const i of [0,4,8,12]){f(i,0,1,16,'b7ab8d');f(0,i,16,1,'b7ab8d');}
});
texture('block/plotter_ink',(p,f)=>f(0,0,16,16,'493a31'));
for(const [key,ru] of Object.entries(devices)){
  const variants={};
  if(key==='wire_clip'){
    for(const [dir,x,y] of [['north',0,0],['east',0,90],['south',0,180],['west',0,270],['up',270,0],['down',90,0]])
      variants['facing='+dir]={model:id('block/'+key),x,y};
    block(key,ru,{parent:'minecraft:block/block',textures:baseTextures,elements:[
      box([5,5,15],[11,11,16],'cast_iron'),box([5.5,6,13],[10.5,10,15],'ivory'),
      box([5.5,7,10],[7.5,9,13],'brass',{north:'lug_screw'}),box([8.5,7,10],[10.5,9,13],'brass',{north:'lug_screw'}),
      box([5.5,5.5,11],[10.5,7,12],'bakelite'),box([5.5,9,11],[10.5,10.5,12],'bakelite')
    ]},variants);
    continue;
  }
  if(meters.includes(key))texture('block/'+key+'_symbol',(p,f)=>{
    metal(p,f,enamel);
    const glyph={ammeter:['01110','10001','11111','10001','10001'],voltmeter:['10001','10001','10001','01010','00100'],wattmeter:['10001','10001','10101','10101','01010']}[key];
    glyph.forEach((row,y)=>[...row].forEach((b,x)=>{if(b==='1')f(3+x*2,3+y*2,2,2,black);}));
  });
  texture('block/'+key+'_paint',(p,f)=>metal(p,f,finishes[key]));
  for(const on of [false,true]){
    const k=key+(on?'_on':'');
    for(const [i,dir] of ['north','east','south','west'].entries())
      variants['facing='+dir+',lit='+on]={model:id('block/'+k),y:90*i};
    paintDevice(key,on,finishes[key],k);
    const model=machine(key,on,k);
    json(assets+'models/block/'+k,model);
    if(on)block(key,ru,machine(key,false,key),variants);
  }
}

json(data+'loot_table/blocks/creative_voltage_source',{type:'minecraft:block',pools:[]});
name('block.silentwars.creative_voltage_source','Творческий источник напряжения','Creative Voltage Source');
name('grid.silentwars.graph_voltage','Напряжение: %s В','Voltage: %s V');
name('grid.silentwars.graph_time','−8 с                         Сейчас','−8 s                             Now');
name('grid.silentwars.unlimited','Без топлива','Fuel-free');
name('grid.silentwars.source_on','Выход вкл.','Output on');
name('grid.silentwars.source_off','Выход выкл.','Output off');
name('grid.silentwars.waveform_peak','Пик · %s В','Peak · %s V');
name('grid.silentwars.waveform_0','Постоянное','DC');
name('grid.silentwars.waveform_1','0,25 Гц','0.25 Hz');
name('grid.silentwars.waveform_2','0,5 Гц','0.5 Hz');
name('grid.silentwars.waveform_3','1 Гц','1 Hz');

// Emit only data. GridGeometry rotates the same geometry on client and dedicated server.
const entries=Object.entries(layouts).map(([key,{elements,pins}])=>{
  const array=rows=>rows.map(row=>'{'+row.join(',')+'}').join(',\n                ');
  return '        register("'+key+'", '+true+', new double[][] {'+
    array(pins)+'}, new double[][] {\n                '+array(elements.map(e=>[...e.from,...e.to]))+'});';
});
writeFileSync('src/main/java/me/barbieloth/silentwars/industry/GridLayouts.java',
  '// Generated by tools/industry.mjs from the block model boxes.\npackage me.barbieloth.silentwars.industry;\n\n'+
  'import static me.barbieloth.silentwars.industry.GridGeometry.register;\n\nfinal class GridLayouts {\n    static void load() {\n'+entries.join('\n')+'\n    }\n}\n');

json(assets+'blockstates/splice',{variants:{'':{model:id('block/splice')}}});
json(assets+'models/block/splice',{textures:baseTextures,elements:[]});
name('block.silentwars.splice','Кабельный отвод','Cable splice');
function appendTag(path, additions) {
  const file=root+path+'.json';
  const tag=existsSync(file)?JSON.parse(readFileSync(file,'utf8')):{replace:false,values:[]};
  tag.values=[...new Set([...tag.values,...additions])];
  json(path,tag);
}
appendTag('data/minecraft/tags/block/mineable/pickaxe',pickaxe);
appendTag('data/minecraft/tags/block/needs_iron_tool',iron);
appendTag('data/silentwars/tags/block/conductive_ground',[
  'minecraft:copper_block','minecraft:iron_block','minecraft:water',
  'minecraft:wet_sponge','minecraft:clay','minecraft:mud'
]);



const ref = s => Object.hasOwn(parts,s)||Object.hasOwn(devices,s)||Object.hasOwn(hardware,s)||s==='meter'||minerals.some(m=>m[2]===s) ? id(s) : 'minecraft:'+s;
function craft(output,count,ingredients) {
  json(data+'recipe/'+output,{type:'minecraft:crafting_shapeless',ingredients:ingredients.split(' ').map(ref),result:{id:id(output),count}});
}
function shaped(output,count,pattern,key) {
  json(data+'recipe/'+output,{type:'minecraft:crafting_shaped',pattern:pattern.split('/'),
    key:Object.fromEntries(Object.entries(key).map(([c,s])=>[c,ref(s)])),result:{id:id(output),count}});
}
craft('copper_wire',8,'copper_ingot copper_ingot');
craft('insulated_cable',8,'copper_wire copper_wire copper_wire copper_wire black_wool');
craft('solder',6,'tin_ingot lead_ingot');
craft('brass_ingot',2,'zinc_ingot copper_ingot');
craft('nichrome',3,'nickel_ingot iron_ingot graphite_powder');
craft('ceramic_insulator',4,'brick white_dye');
craft('resistor',4,'graphite_powder ceramic_insulator copper_wire');
craft('capacitor',3,'aluminium_ingot paper copper_wire');
craft('diode',4,'silicon_wafer copper_wire solder');
craft('transistor',3,'silicon_wafer diode copper_wire');
craft('fuse',4,'glass_pane tin_ingot copper_wire');
craft('relay',2,'coil iron_nugget silver_ingot');
craft('filament',4,'tungsten_ingot copper_wire');
craft('solar_cell',2,'silicon_wafer silver_ingot glass_pane');
craft('battery_cell',2,'lithium_carbonate cobalt_ingot graphite_powder aluminium_ingot');
craft('circuit_board',2,'copper_wire copper_wire paper sulfur_powder slime_ball');
craft('control_board',1,'circuit_board resistor transistor capacitor solder');
craft('etching_batch',1,'copper_wire copper_wire paper sulfur_powder slime_ball');
craft('diode_batch',1,'silicon_wafer copper_wire solder');
craft('transistor_batch',1,'silicon_wafer diode copper_wire');
craft('pcb_mounting_batch',1,'circuit_board resistor transistor capacitor solder');
craft('electronics_assembler',1,'electric_motor iron_ingot aluminium_ingot copper_wire glass_pane');
craft('board_tester',1,'meter iron_ingot copper_wire resistor glass_pane');
craft('thermal_generator',1,'generator control_board steel_beam copper_wire');
craft('ground_rod',1,'copper_ingot copper_ingot iron_ingot');
craft('grid_transformer',1,'coil coil ceramic_insulator iron_ingot control_board');
craft('analog_board_socket',1,'circuit_board ceramic_insulator copper_wire iron_ingot');
craft('analog_board',1,'circuit_board resistor capacitor coil solder');
shaped('coil',2,'WWW/WIW/WWW',{W:'copper_wire',I:'iron_ingot'});
shaped('electric_motor',1,'ICI/BRB/ICI',{I:'iron_ingot',C:'coil',B:'brass_ingot',R:'redstone'});
shaped('overhead_tool',1,' B /ICI/ S ',{B:'brass_ingot',I:'iron_ingot',C:'coil',S:'stick'});
shaped('surface_tool',1,' BI/CS /S  ',{B:'brass_ingot',I:'iron_ingot',C:'ceramic_insulator',S:'stick'});
shaped('wire_cutters',1,'I I/ B /S S',{I:'iron_ingot',B:'brass_ingot',S:'stick'});
craft('meter',1,'compass copper_wire resistor redstone');
shaped('generator',1,'III/CFM/IBI',{I:'iron_ingot',C:'coil',F:'furnace',M:'electric_motor',B:'brass_ingot'});
shaped('solar_panel',1,'GGG/SSS/ACA',{G:'glass',S:'solar_cell',A:'aluminium_ingot',C:'control_board'});
shaped('battery_bank',1,'IFI/BBB/ICI',{I:'iron_ingot',F:'fuse',B:'battery_cell',C:'control_board'});
shaped('crusher',1,'IHI/PMP/III',{I:'iron_ingot',H:'hopper',P:'piston',M:'electric_motor'});
shaped('electric_furnace',1,'IFI/NBN/ICI',{I:'iron_ingot',F:'fuse',N:'nichrome',B:'blast_furnace',C:'coil'});
shaped('wafer_cutter',1,'TDT/IMI/BCB',{T:'titanium_ingot',D:'diamond',I:'iron_ingot',M:'electric_motor',B:'brass_ingot',C:'circuit_board'});
craft('wire_clip',8,'ceramic_insulator copper_wire iron_nugget');
craft('junction',2,'ceramic_insulator copper_ingot brass_ingot');
craft('disconnect',1,'lever relay fuse ceramic_insulator');
craft('industrial_lamp',2,'glass filament copper_wire iron_nugget');
craft('light_cable',8,'copper_wire copper_wire honeycomb');
craft('heavy_cable',4,'copper_wire copper_wire copper_wire copper_wire copper_wire copper_wire black_wool slime_ball');
craft('aluminium_cable',8,'aluminium_ingot aluminium_ingot black_wool');
craft('brass_cable',6,'brass_ingot honeycomb');
craft('nichrome_cable',4,'nichrome ceramic_insulator');
craft('logic_board',1,'control_board circuit_board transistor resistor diode solder');
craft('contactor',1,'relay relay coil iron_ingot ceramic_insulator');
craft('signal_relay',1,'relay redstone control_board');
craft('circuit_breaker',1,'disconnect fuse coil iron_ingot');
craft('ammeter',1,'meter coil glass');
craft('graph_plotter',1,'meter paper control_board glass');
craft('voltmeter',1,'meter resistor glass');
craft('wattmeter',1,'meter transistor glass');
craft('grid_port',1,'control_board relay coil fuse aluminium_ingot');
for(const [key,[,ingredients]] of Object.entries(hardware))craft(key,frames.has(key)?4:1,ingredients);
// Give the whole starter chain to the recipe book when copper becomes available.
const recipes = [
  ...Object.keys(parts).filter(k => k !== 'silicon_wafer' && k !== 'unverified_control_board'),
  ...Object.keys(devices).filter(k => k !== 'creative_voltage_source'),...Object.keys(hardware),
  ...minerals.flatMap(([, ,product]) => ['smelting','blasting'].map(type => product+'_from_'+type))
].map(id);
json(data+'advancement/recipes/industry',{
  parent:'minecraft:recipes/root',
  criteria:{copper:{trigger:'minecraft:inventory_changed',conditions:{items:[{items:'minecraft:copper_ingot'}]}}},
  requirements:[['copper']],rewards:{recipes}
});
name('itemGroup.silentwars.industry','Silent Wars · Промышленность','Silent Wars · Industry');
name('block.silentwars.grid_port','Буферный накопитель','Buffer bank');
name('gamerule.silentwars.closed_circuits','Замкнутые электрические цепи','Closed electrical circuits');
name('item.silentwars.pcb_mounting_batch','Набор для монтажа плат','PCB Mounting Batch');
name('item.silentwars.meter','Мультиметр','Multimeter');
const labels={
  feed:['Сырьё','Input'], product:['Продукт','Product'], fuel:['Топливо','Fuel'], pcb_slot:['Схема','Board'],
  electronics_inputs:['Заготовка и выход за цикл','Input and output per cycle'],
  electronics_result:['%s → %s × %s','%s → %s × %s'],
  storage:['Запас энергии','Energy stored'],lines:['Линий · %s','Lines · %s'],
  run:['Работа','Running'], idle:['Ожидание','Standby'], full_output:['Выход занят','Output full'],
  structure_incomplete:['Нет секций','Incomplete'],
  structure_sections:['Секции %s / %s','Sections %s / %s'],
  structure_guide:['Все секции смотрят в ту же сторону','Face every section the same way'],
  structure_part:['%s: назад %s, вверх %s','%s: %s back, %s up'],
  low_power:['Нет энергии','Low power'], power_set:['Выход · %s В','Output · %s V'],
  control:['Управление','Control'], enabled:['Разрешено','Enabled'], disabled:['Отключено','Disabled'],
  input_signal:['Сигнал · %s / 15','Signal · %s / 15'], charge:['Заряд','Charge'],
  pin_positive:['Вход (+)','Input (+)'],
  pin_negative:['Выход (−)','Output (−)'],
  pin_reference:['Опорная клемма напряжения','Voltage reference terminal'],
  pin_primary:['Первичная обмотка · клемма %s','Primary winding · terminal %s'],
  pin_secondary:['Вторичная обмотка · клемма %s','Secondary winding · terminal %s'],
  pin_ground:['Заземление','Ground'],
  pin_input:['Входная клемма %s','Input terminal %s'],
  pin_output:['Выходная клемма %s','Output terminal %s'],
  pin_bidirectional:['Вход / выход · клемма %s','Input / output · terminal %s'],
  pin_through:['Проходная клемма %s','Through terminal %s'],
  pin_channel:[' · канал %s',' · channel %s'],
  pin_busy:[' · занята',' · occupied'],
  pin_free:[' · свободна',' · free'],
  limited:[' · Ограничение тока',' · Current limited'],
  cable_overrated:[' · Превышен номинальный ток',' · Cable current above rating'],
  temperature:['%s °C','%s °C'],
  heat_tripped:[' · Тепловая защита',' · Thermal protection'],
  heat_alarm:['Перегрев','Overheated'],
  analog_resistor:['Резистор','Resistor'],
  analog_capacitor:['Конденсатор','Capacitor'],
  analog_inductor:['Катушка','Inductor'],
  analog_series:['Последовательная цепь RLC','Series RLC circuit'],
  turns_ratio:['Витки %s : %s','Turns %s : %s'],
  isolated_windings:['Изолированные обмотки','Isolated windings'],
  transformer_hint:['Две пары клемм переменного тока','Two pairs of AC terminals'],
  ground_disconnected:['Нет контакта с грунтом','No ground contact'],
  probe_first:['Первый щуп установлен. Выберите вторую клемму.','First probe set. Select the other terminal.'],
  probe_unavailable:['Нет общего измеряемого контура','No shared measurable circuit'],
  tripped:[' · Автомат отключён',' · Breaker tripped'],
  pcb:['Редактор платы','Board editor'],
  trace:['Дорожка','Trace'],input:['Вход','Input'],output:['Выход','Output'],
  invert:['Инвертор','Inverter'],attenuate:['Резистор −2','Resistor −2'],boost:['Усилитель','Buffer'],
  erase:['Ластик','Eraser'],save:['Сохранить','Save'],
  ready:['Цепь собрана','Circuit complete'],invalid:['Проверьте схему и слот платы','Check board layout and slot'],
  pins:['Установите один вход I и один выход O','Place one input I and one output O'],
  broken:['Разрыв цепи','Open circuit'],shorted:['Замыкание или лишняя ветвь','Short or extra branch'],
  island:['Есть неподключённые элементы','Disconnected elements'],
  pcb_hint:['ЛКМ — монтаж   ПКМ — стереть','LMB place   RMB erase'],
  saved:['Схема записана','Layout saved'],installed:['Плата установлена','Board installed'],
  meter_hint:['ПКМ — измерить. Shift + ПКМ по источнику — сменить напряжение','Use to measure. Sneak-use on a source to change voltage'],
  cable_hint:['Кабель во второй руке задаёт материал новой трассы','Hold cable in your off hand to select a new run’s material'],
  preview:['%s м • требуется кабеля ×%s','%s m • cable required ×%s'],
  mark:['Отмечено начало выреза','Cut start marked'],
  dyed:['Цвет изоляции изменён','Insulation recoloured'],
  tap:['Точка отвода выбрана. Продолжите провод или нажмите ПКМ в воздухе для отмены','Branch point selected. Continue wiring or use in air to cancel'],
  surface_hint:['ПКМ — по поверхности, левый Ctrl или Shift — по осям. ПКМ по проводу — отвод или продолжение. Краситель во второй руке — окраска.','Use on surfaces to route, left Ctrl or Shift for axis order. Use on cable to branch or resume. Dye in off hand to recolour.'],
  cut_hint:['Отметьте две точки настенного провода или нажмите на клемму для снятия линии.','Mark two points on a surface cable or use on a terminal to remove the line.'],
  profile:["Провисание · %s   Кабель · %s","Sag · %s   Cable · %s"],
  sag_0:["малое","low"],
  sag_1:["среднее","medium"],
  sag_2:["сильное","high"],
  gauge_0:["тонкий","thin"],
  gauge_1:["обычный","standard"],
  gauge_2:["толстый","thick"],
  spool_hint:["До монтажа в воздухе · ПКМ — провисание, Shift + ПКМ — толщина","Before installation · right-click in air for sag, Shift + right-click for thickness"],
  resume:["Продолжение трассы · участков %s","Route resumed · %s segments"],
  draft:["Свободный конец · участков %s · длина %s м","Open end · %s segments · %s m"],
  route_limit:["Проверьте точки · до %s м и %s участков","Check points · up to %s m and %s segments"],
  start:['Начало линии · %s · повторный ПКМ для сброса','Start · %s · click again to cancel'],
  reset:['Начало линии сброшено','Wire start cleared'],
  length:['Максимальный пролёт — %s блоков','Maximum span · %s blocks'],
  full:['Нет свободной клеммы или линия уже есть','No free terminal or already connected'],
  blocked:['Кабель задевает препятствие или чанк не загружен','Cable obstructed or chunk unloaded'],
  unfinished:[' · Свободный конец',' · Open end'],
  cost:['Нужно ×%s · %s','Need ×%s · %s'],
  connected:['Линия подключена · %s м','Connected · %s m'],
  cut:['Линия снята','Disconnected'],
  on:['Рубильник замкнут','Switch closed'],
  off:['Рубильник разомкнут','Switch open'],
  status:['%s/%s J · линий %s · вход %s · выход %s · %s%% · %s','%s/%s J · links %s · in %s · out %s · %s%% · %s']
};
for(const [key,values] of Object.entries(labels))name('grid.silentwars.'+key,...values);
for(const [index,lang] of ['ru_ru','en_us'].entries()){
  const path=assets+'lang/'+lang+'.json';
  const original=readFileSync(root+path,'utf8');
  const current=JSON.parse(original);
  const entries=Object.entries(translations).map(([k,v])=>'  '+JSON.stringify(k)+': '+JSON.stringify(v[index]));
  const keep=original.split(/\r?\n/).slice(1).filter(line=>!Object.hasOwn(translations,line.match(/^\s*"([^"]+)"/)?.[1])).join('\n');
  const result='{\n'+entries.join(',\n')+',\n'+keep;
  const parsed=JSON.parse(result);
  for(const key of Object.keys(current)) if(!Object.hasOwn(parsed,key)) throw Error(key);
  write(path,result);
}
