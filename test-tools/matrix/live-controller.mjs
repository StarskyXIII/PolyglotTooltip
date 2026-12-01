import path from 'node:path';
import {Bridge} from '../name-audit/runner/bridge.mjs';
import {read, save, sameOwned, pause} from '../legacy112/name-table/runtime-common.mjs';

const [run] = process.argv.slice(2);
const config = await read(path.join(run, 'config.json')), owner = await read(path.join(run, 'process.json'));
let bridge = null;
const call = (method, params = {}, timeout = 240000) => bridge.call(method, params, timeout);
const record = (name, value) => save(path.join(run, name + '.json'), value);
const ids = rows => [...new Set(rows.map(row => row.id))];

const REPO_ITEMS = ['stone', 'cobblestone', 'iron_ingot', 'iron_ore', 'gold_ingot', 'diamond', 'dirt'].map(item => ({item: 'minecraft:' + item}));
const REPO_QUERIES = [
  {query: 'stone', expect: ['minecraft:stone', 'minecraft:cobblestone']},
  {query: 'iron', expect: ['minecraft:iron_ingot', 'minecraft:iron_ore']},
  {query: 'iron ingot', expect: ['minecraft:iron_ingot']},
  // rv6 compiles the whole query as one pattern; the -term exclusion exists only in AE2-UEL.
  {query: 'stone -cobble', expect: ['minecraft:stone'], uelOnly: true},
  {key: 'tile.stone.stone.name', expect: ['minecraft:stone']},
  {key: 'item.ingotIron.name', expect: ['minecraft:iron_ingot']},
];
const TERMINAL_QUERIES = [
  {query: 'stone', expect: ['minecraft:stone', 'minecraft:cobblestone']},
  {query: 'iron', expect: ['minecraft:iron_ore', 'minecraft:iron_block']},
  {key: 'tile.stone.stone.name', expect: ['minecraft:stone']},
];

function judge(entry, found) {
  return {query: entry.query, found, expect: entry.expect, pass: entry.expect.every(id => found.includes(id))};
}

async function waitFor(test, deadlineMs, label) {
  const deadline = Date.now() + deadlineMs;
  let state = null;
  while (Date.now() < deadline) {
    if (!bridge) {
      try { bridge = await Bridge.connect(config.port); } catch { await pause(2000); continue; }
    }
    try { state = await call('status', {}, 15000); } catch { await pause(2000); continue; }
    sameOwned(state, config, owner);
    if (test(state)) return state;
    if (state.screen?.endsWith('.GuiDisconnected')) {
      await record('disconnected-' + Date.now(), {label, screen: state.screen, world: state.world, ticks: state.ticks});
      throw new Error(label + ': integrated server disconnected the client');
    }
    await pause(1000);
  }
  throw new Error(label + ' deadline: ' + JSON.stringify(state && state.screen));
}

async function terminalSearch(query) {
  await call('ae.ui', {focused: true});
  await call('input.key', {key: 14, repeat: 64});
  await call('input.type', {text: query});
  await call('wait.ticks', {ticks: 5});
  return call('ae.ui', {});
}

async function ae2(state = null) {
  const rv6 = Boolean(state && state.mods.some(mod => mod.id === 'appliedenergistics2' && /^rv6/.test(mod.version)));
  const result = {rv6, skipped: rv6 ? REPO_QUERIES.filter(entry => entry.uelOnly).map(entry => entry.query) : [], repo: [], terminal: [], tooltips: {}, recipeViewer: []};
  const {keys} = await call('probe.coreItem', {keys: ['tile.stone.stone.name','item.ingotIron.name'], languages: []});
  const localized = entry => entry.key ? {...entry, query: keys[entry.key].standard} : entry;
  const setup = await call('ae.setup', {items: REPO_ITEMS});
  await record('ae-setup', setup);
  for (const entry of REPO_QUERIES.map(localized).filter(entry => !(rv6 && entry.uelOnly))) {
    const observed = await call('ae.search', {query: entry.query});
    result.repo.push(judge(entry, ids(observed.items)));
  }
  await call('ae.search', {query: ''});
  await record('repo-results', result.repo);
  // Load and generate the chunk first: a block set in a chunk that is generated later is overwritten.
  await call('world.command', {command: '/tp @p 0 5 3'});
  await call('wait.ticks', {ticks: 60});
  await record('ae-world', await call('ae.world', {}));
  await call('wait.ticks', {ticks: 20});
  await record('ae-world-open', await call('ae.world', {open: true}));
  await call('wait.ticks', {ticks: 20});
  const opened = await call('ae.ui', {});
  await record('terminal-open', opened);
  for (const entry of TERMINAL_QUERIES.map(localized)) {
    const observed = await terminalSearch(entry.query);
    await record('terminal-' + entry.query.replace(/[^a-z0-9]+/gi, '_') + '-' + result.terminal.length, observed);
    result.terminal.push({...judge(entry, ids(observed.rows)), screen: observed.class, typed: observed.query});
  }
  await record('terminal-results', result.terminal);
  for (const item of ['minecraft:stone', 'minecraft:iron_ingot']) {
    const observed = await call('pack.item', {item});
    result.tooltips[item] = {name: observed.nativeName, tooltip: observed.tooltip};
  }
  const tooltipStone = result.tooltips['minecraft:stone'].tooltip.join('\n');
  const tooltipIron = result.tooltips['minecraft:iron_ingot'].tooltip.join('\n');
  result.tooltipPass = /Stone/.test(tooltipStone) && /Iron Ingot/.test(tooltipIron);
  await call('screen.close');
  for (const entry of [{query: 'stone', expect: ['minecraft:stone']}, {query: 'iron ingot', expect: ['minecraft:iron_ingot']}]) {
    const observed = await call('jei.search', {query: entry.query});
    const found = ids(observed.rows.filter(row => row.id));
    result.recipeViewer.push({query: entry.query, count: observed.count, pass: entry.expect.every(id => found.includes(id))});
  }
  await call('jei.search', {query: ''});
  result.pass = [...result.repo, ...result.terminal, ...result.recipeViewer].every(entry => entry.pass) && result.tooltipPass;
  return result;
}

const GRID_QUERIES = [
  {query: 'diamond', expect: ['minecraft:diamond']},
  {query: 'emerald', expect: ['minecraft:emerald']},
  {query: '钻石', expect: ['minecraft:diamond']},
  {query: '鑽石', expect: ['minecraft:diamond']},
];

async function rs() {
  const result = {grid: [], tooltips: {}};
  await record('rs-setup', await call('rs.world', {operation: 'setup'}));
  await call('wait.ticks', {ticks: 20});
  await record('rs-insert', await call('rs.world', {operation: 'insert'}));
  await call('wait.ticks', {ticks: 10});
  await record('rs-open', await call('rs.world', {operation: 'open', kind: 'item'}));
  await call('wait.ticks', {ticks: 20});
  await record('grid-open', await call('rs.ui', {}));
  for (const entry of GRID_QUERIES) {
    await call('rs.ui', {query: entry.query});
    await call('wait.ticks', {ticks: 5});
    const observed = await call('rs.ui', {});
    await record('grid-' + result.grid.length, observed);
    // The fixture also stores a diamond renamed "Literal fixture diamond 314"; custom names match natively, so leave them out.
    const byKey = new Map(observed.retained.filter(row => !row.literal).map(row => [row.key, row.id]));
    const found = [...new Set(observed.visible.map(key => byKey.get(key)).filter(Boolean))];
    result.grid.push({...judge(entry, found), typed: observed.query});
  }
  const observed = await call('pack.item', {item: 'minecraft:diamond'});
  result.tooltips['minecraft:diamond'] = {name: observed.nativeName, tooltip: observed.tooltip};
  result.tooltipPass = /Diamond/.test(observed.tooltip.join(' '));
  await call('screen.close');
  if (config.rsFluids) result.fluids = await rsFluids();
  result.pass = result.grid.every(entry => entry.pass) && result.tooltipPass && (!result.fluids || result.fluids.pass);
  return result;
}

// Grid item tooltips come from the layer-1 tooltip event, so they keep the secondary line with the rs integration off;
// fluid search and fluid tooltips belong to the rs integration.
async function rsFluids() {
  const result = {};
  await record('rs-open-item-warm', await call('rs.world', {operation: 'open', kind: 'item'}));
  await call('wait.ticks', {ticks: 20});
  await call('rs.ui', {query: ''});
  const items = await call('rs.ui', {warm: true});
  await record('grid-item-warm', items);
  const diamond = items.retained.find(row => row.id === 'minecraft:diamond' && !row.literal && row.tooltip);
  result.itemTooltip = diamond ? diamond.tooltip : null;
  result.itemTooltipPass = Boolean(diamond) && diamond.tooltip.split('\n').some(line => plain(line) === 'Diamond');
  await call('screen.close');
  await record('rs-open-fluid', await call('rs.world', {operation: 'open', kind: 'fluid'}));
  await call('wait.ticks', {ticks: 20});
  await call('rs.ui', {query: 'water'});
  await call('wait.ticks', {ticks: 5});
  const searched = await call('rs.ui', {});
  await record('grid-fluid-water', searched);
  const byKey = new Map(searched.retained.map(row => [row.key, row.id]));
  const found = [...new Set(searched.visible.map(key => byKey.get(key)).filter(Boolean))];
  result.search = {...judge({query: 'water', expect: ['water']}, found), typed: searched.query};
  if (found.includes('lava')) result.search.pass = false;
  await call('rs.ui', {query: ''});
  const warm = await call('rs.ui', {warm: true});
  await record('grid-fluid-warm', warm);
  const water = warm.retained.find(row => row.id === 'water');
  result.fluidTooltip = water ? water.tooltip : null;
  const hasLine = Boolean(water && water.tooltip) && water.tooltip.split('\n').some(line => plain(line) === 'Water');
  result.fluidTooltipPass = hasLine;
  await call('screen.close');
  result.pass = result.itemTooltipPass && result.search.pass && result.fluidTooltipPass;
  return result;
}

const plain = text => String(text ?? '').replace(/§./g, '').trim();
const hasMod = (state, id) => state.mods.some(mod => mod.id === id);

function expectedNames(dictionary, primary, current) {
  return [...new Set(Object.entries(dictionary).filter(([language]) => language !== current)
    .map(([, value]) => plain(value)).filter(value => value && value !== plain(primary)))];
}

function parseWhy(observed) {
  const field = suffix => observed.messages.find(message => message.key === 'polyglottooltip.command.' + suffix);
  const arg = (message, index = 0) => message?.args?.[index];
  const integrations = field('integrations');
  const disabledText = integrations && arg(integrations)?.key !== 'polyglottooltip.command.none' ? arg(integrations).text : '';
  const languages = {};
  for (const message of observed.messages) {
    const kind = (message.key || '').replace('polyglottooltip.command.', '');
    if (['hit', 'fallback', 'missing'].includes(kind)) languages[arg(message).text] = {kind, value: arg(message, 1)?.text ?? ''};
  }
  const parsed = {
    key: arg(field('key'))?.text ?? null, primary: arg(field('primary'))?.text ?? null,
    standard: arg(field('standard'))?.text ?? null, match: (arg(field('match'))?.key || '').endsWith('.yes'),
    languages, resolver: arg(field('resolver'))?.text ?? null, disabledText,
    disabled: [...disabledText.matchAll(/(?:^|, )([a-z0-9-]+) \(/g)].map(match => match[1]),
  };
  parsed.parsable = Boolean(field('key') && field('primary') && field('match') && integrations);
  return parsed;
}

async function why(label, languages) {
  await call('world.command', {command: '/replaceitem entity @p slot.weapon.mainhand minecraft:stone'});
  await call('wait.ticks', {ticks: 10});
  const observed = await call('client.command', {command: '/polyglot why', capture: true});
  const parsed = parseWhy(observed);
  parsed.pass = parsed.parsable && parsed.key === 'tile.stone.stone.name' && parsed.match && !parsed.disabledText
    && languages.every(language => parsed.languages[language] && parsed.languages[language].kind !== 'missing');
  await record('why-' + label, {observed, parsed});
  return parsed;
}

function topLayout(capture) {
  const {text: draws, x, y, width, height} = capture.matched;
  return {draws, x, y, width, height};
}

async function nativeTop(target, title) {
  await call('hud.settings', {modName: true, timeout: 100, nativeTop: true});
  try {
    const capture = await call('hud.capture', {kind: 'top', text: title, name: `pt112-native-${target}-${Date.now()}.png`});
    return topLayout(capture);
  } finally {
    await call('hud.settings', {modName: true, timeout: 100, nativeTop: false});
  }
}

// Compare the same target, position and TOP settings with the product integration briefly disabled.
function inlineTop(layout, native, primary, suffix, mod) {
  const title = native.draws.find(draw => plain(draw.text) === primary);
  if (!title) return false;
  const appended = title.text.replace(/(?:§r)+$/i, '') + suffix;
  return layout.height === native.height && layout.draws.length === native.draws.length
    && layout.draws.some(draw => draw.y === title.y && draw.x + draw.width <= layout.x + layout.width
      && draw.text.replace(/(?:§r)+$/i, '') === appended && draw.width > title.width)
    && (!mod || native.draws.some(line => plain(line.text) === mod && layout.draws.some(draw =>
      draw.text === line.text && draw.y === line.y && draw.y > title.y)));
}

async function hudCheck(state, keys, current) {
  const kinds = [...(hasMod(state, 'theoneprobe') ? ['top'] : []), ...(hasMod(state, 'waila') ? ['waila'] : [])];
  const result = {kinds, checks: []};
  if (!kinds.length) throw new Error('Expected a supported HUD');
  try {
    result.settings = await call('hud.settings', {modName: true, timeout: 100});
    // Generate and populate the arena chunks first: populators such as Underground Biomes replace stone placed earlier.
    await call('world.command', {command: '/tp @p 48 5 3'});
    // Let the preceding diagnostic chat fade before taking the screenshots.
    await call('wait.ticks', {ticks: 220});
    await call('hud.world', {prepare: true, target: 'stone'});
    await call('wait.ticks', {ticks: 25});
    for (const [target, title, dictionary] of Object.entries(keys).map(([target, row]) => [target, row.standard, row.dictionary])) {
      const aim = await call('hud.world', {target});
      await call('wait.ticks', {ticks: 25});
      for (const kind of kinds) {
        const expected = expectedNames(dictionary, title, current);
        const row = {target, kind, title, expected, aim};
        try {
          const observed = await call('hud.capture', {kind, name: `pt112-${config.pack}-${kind}-${target}-${Date.now()}.png`, text: title}, 60000);
          row.path = observed.path;
          row.draws = observed.matched?.text || [];
          row.text = (observed.matched?.text || []).map(entry => plain(entry.text));
          if (kind === 'top') {
            row.layout = topLayout(observed);
            row.native = await nativeTop(target, title);
            row.pass = expected.length > 0 && inlineTop(row.layout, row.native, plain(title),
              ' (' + expected.join(' / ') + ')', 'Minecraft');
          } else {
            row.pass = expected.length > 0 && row.text.includes(plain(title)) && expected.every(name => row.text.includes(name));
          }
        } catch (error) { row.error = String(error.message || error); row.pass = false; }
        result.checks.push(row);
      }
    }
    if (config.pack === 'nomiceu' && kinds.includes('top')) {
      await call('world.command', {command: '/setblock 54 4 0 gregtech:machine 0 replace {MetaId:"gregtech:quantum_tank.uhv",MetaTileEntity:{FluidInventory:{FluidName:"oxygen",Amount:1000}}}'});
      const aim = await call('hud.world', {target: 'furnace'});
      await call('wait.ticks', {ticks: 30});
      try {
        const capture = await call('hud.capture', {kind: 'top', name: 'pt112-tank-' + Date.now() + '.png', text: 'Quantum Tank V'});
        const native = await nativeTop('tank', '量子缸 V');
        const layout = topLayout(capture);
        result.tank = {aim, draws: layout.draws, layout, native, tree: capture.matched.tree, path: capture.path,
          pass: inlineTop(layout, native, '量子缸 V', ' (Quantum Tank V)', 'GregTech')
            && inlineTop(layout, native, 'Tank: 气态氧', ' (Oxygen Gas)')};
      } catch (error) { result.tank = {aim, error: String(error.message || error)}; }
    }
  } catch (error) { result.error = String(error.message || error); }
  finally { result.restored = await call('hud.settings', {restore: true}).catch(error => String(error.message || error)); }
  result.pass = !result.error && result.checks.length === kinds.length * 3 && result.checks.every(row => row.pass)
    && (config.pack !== 'nomiceu' || result.tank?.pass === true);
  return result;
}

const lower = text => plain(text).toLowerCase();
const hasLineWith = (lines, name) => (lines || []).some(line => plain(line) === name);
const containsName = (text, name) => String(text || '').split('\n').some(line => plain(line) === name);
function expectation(id, hit, extra = {}) {
  return {integration: id, ...extra, pass: Boolean(hit)};
}

function partsExpectation(id, parts, extra = {}) {
  return {integration: id, parts, ...extra, pass: Object.values(parts).every(Boolean)};
}

async function step(result, name, action) {
  try { result[name] = await action(); } catch (error) { result[name] = {pass: false, error: String(error.message || error)}; }
  await call('screen.close').catch(() => {});
  await record('peripheral-' + name, result[name]);
}

async function aeFluid() {
  const widgets = await call('ae.fluid.widgets', {});
  const emptyUnchanged = !/Water|Lava/.test(String(widgets.empty.tank) + String(widgets.empty.slot));
  await call('world.command', {command: '/tp @p 0 5 3'});
  await call('wait.ticks', {ticks: 60});
  await record('ae-fluid-world', await call('ae.world', {fluid: true}));
  await call('wait.ticks', {ticks: 20});
  await record('ae-fluid-open', await call('ae.world', {open: true}));
  await call('wait.ticks', {ticks: 20});
  const hover = await call('ae.fluid.hover', {});
  const english = {water: 'Water', lava: 'Lava'}[hover.fluid];
  const parts = {tankWater: containsName(widgets.water.tank, 'Water'), slotWater: containsName(widgets.water.slot, 'Water'),
    tankLava: containsName(widgets.lava.tank, 'Lava'), terminal: hasLineWith(hover.lines, english)};
  const result = partsExpectation('ae2', parts, {widgets, hover, emptyUnchanged});
  result.pass = result.pass && emptyUnchanged;
  return result;
}

async function aeLabels() {
  await call('world.command', {command: '/tp @p 4 5 3'});
  await call('wait.ticks', {ticks: 40});
  await record('ae-interface-world', await call('ae.world', {mode: 'interface'}));
  await call('wait.ticks', {ticks: 40});
  await record('ae-interface-open', await call('ae.world', {mode: 'interface', open: true}));
  await call('wait.ticks', {ticks: 40});
  const before = await call('ae.interface', {});
  const entry = before.rows.find(row => row.raw);
  if (!entry) return {integration: 'ae2', pass: false, error: 'no interface entry', before};
  const candidates = [entry.raw + '.name', entry.raw];
  const keys = await call('probe.coreItem', {keys: candidates, languages: ['en_us']});
  const english = candidates.map(key => keys.keys[key] && keys.keys[key].dictionary && keys.keys[key].dictionary.en_us).find(Boolean);
  const word = english && plain(english).toLowerCase().split(/\s+/).find(part => part.length > 2 && !lower(entry.label).includes(part));
  // Older AE2-UEL builds send the label already localized on the server, so there is no key to look up.
  if (!english && entry.raw === entry.label && !('searchFieldNames' in before.queries)) {
    const furnace = (await call('probe.coreItem', {keys: ['tile.furnace.name'], languages: []})).keys['tile.furnace.name'];
    return {integration: 'ae2', nameSearchApplicable: false, pass: plain(entry.label) === plain(furnace.standard),
      reason: 'This terminal only exposes input and output filters; the server supplied the localized furnace label.', before, keys};
  }
  if (!word) return {integration: 'ae2', pass: false, error: 'no secondary label word', before, keys};
  await call('ae.interface', {focus: 'searchFieldNames'});
  await call('input.key', {key: 14, repeat: 64});
  await call('input.type', {text: word});
  await call('wait.ticks', {ticks: 10});
  const after = await call('ae.interface', {});
  return expectation('ae2', after.rows.some(row => row.raw === entry.raw), {label: entry.label, raw: entry.raw, english, word, before, after});
}

async function mekeng() {
  await call('world.command', {command: '/tp @p 20 5 3'});
  await call('wait.ticks', {ticks: 40});
  await record('mek-world', await call('addon.world', {mode: 'gas'}));
  await call('wait.ticks', {ticks: 40});
  await record('mek-open', await call('addon.world', {mode: 'gas', open: true}));
  await call('wait.ticks', {ticks: 40});
  const all = await call('addon.ui', {query: ''});
  const searched = await call('addon.ui', {query: 'hydrogen'});
  await call('addon.ui', {query: ''});
  await call('wait.ticks', {ticks: 5});
  const hover = await call('addon.hover', {});
  const widgets = await call('addon.widgets', {});
  const row = key => widgets.rows.find(entry => entry.key === key) || {lines: []};
  await call('screen.close').catch(() => {});
  await record('mek-config-world', await call('addon.world', {mode: 'gasConfig'}));
  await call('wait.ticks', {ticks: 40});
  await record('mek-config-open', await call('addon.world', {mode: 'gasConfig', open: true}));
  await call('wait.ticks', {ticks: 40});
  const configAll = await call('addon.ui', {query: ''});
  const configSearched = await call('addon.ui', {query: 'hydrogen'});
  const parts = {
    search: searched.rows.includes('hydrogen') && !searched.rows.includes('oxygen'),
    hover: hasLineWith(hover.lines, 'Hydrogen') || hasLineWith(hover.lines, 'Oxygen'),
    slot: hasLineWith(row('mek-slot-hydrogen').lines, 'Hydrogen'), tank: hasLineWith(row('mek-tank-hydrogen').lines, 'Hydrogen'),
    configSearch: configAll.rows.length > 0 && configSearched.rows.length > 0,
  };
  return partsExpectation('mekanismenergistics', parts, {all, searched, hover, configAll, configSearched,
    widgets: widgets.rows.filter(entry => entry.key.startsWith('mek-'))});
}

async function addonSearch(world) {
  const setup = await call('addon.search.setup', {});
  await record('addon-search-setup', setup);
  const result = {};
  if (setup.p2p) {
    const query = '@type=redstone';
    const observed = await call('addon.search.query', {owner: 'p2p', query});
    const types = new Set(observed.p2p.rows.map(row => row.type));
    const nativeHit = observed.p2p.types.some(type => types.has(type.index) && lower(type.currentNative).includes('redstone'));
    result.betterp2p = expectation('betterp2p', observed.p2p.rows.length > 0 && types.size === 1 && !nativeHit,
      {query, rows: observed.p2p.rows, types: observed.p2p.types});
    await call('addon.search.query', {owner: 'p2p', query: ''});
  } else if (setup.p2pStatus === 'skipped_no_type_search') {
    result.betterp2p = expectation('betterp2p', config.slot.betterp2pSearch === setup.p2pStatus,
      {status: setup.p2pStatus});
  }
  if (setup.lazy) {
    const observed = await call('addon.search.query', {owner: 'lazy', query: 'diamond'});
    result.lazyae2 = expectation('lazyae2', observed.lazy.length > 0 && observed.lazy.every(slot => slot.matches), {slots: observed.lazy});
  }
  if (setup.nee) {
    const observed = await call('addon.search.query', {owner: 'nee', query: 'diamond'});
    const rows = observed.nee.rows;
    result.notenoughenergistics = expectation('notenoughenergistics',
      rows.length > 0 && rows.every(row => row.startsWith('minecraft:diamond#')), {rows});
  }
  const expected = [['betterp2p', 'betterp2p'], ['threng', 'lazyae2'], ['neenergistics', 'notenoughenergistics']];
  result.pass = expected.filter(([mod]) => hasMod(world, mod)).every(([, key]) => result[key]?.pass);
  return result;
}

async function fluidCrafting(world) {
  const contents = [['water', 'Water'], ['lava', 'Lava'], ...(hasMod(world, 'mekeng') ? [['hydrogen', 'Hydrogen']] : [])];
  const renders = {};
  for (const [content] of contents) renders[content] = await call('addon.fc', {render: content});
  const widgets = await call('addon.widgets', {});
  const tank = widgets.rows.find(entry => entry.key === 'fc-tank-water') || {lines: []};
  const inspected = await call('addon.fc', {}).catch(error => ({error: String(error.message || error)}));
  const parts = {tank: hasLineWith(tank.lines, 'Water')};
  for (const [content, english] of contents) parts[content] = hasLineWith(renders[content].lines, english);
  return partsExpectation('ae2fc', parts, {renders, tank, inspected});
}

async function extraCells() {
  await call('world.command', {command: '/tp @p 20 5 3'});
  await call('wait.ticks', {ticks: 40});
  await record('ec-world', await call('addon.world', {mode: 'ec'}));
  await call('wait.ticks', {ticks: 40});
  await record('ec-open', await call('addon.world', {mode: 'ec', open: true}));
  await call('wait.ticks', {ticks: 40});
  const all = await call('addon.ui', {query: ''});
  const searched = await call('addon.ui', {query: 'water'});
  await call('addon.ui', {query: ''});
  const selector = await call('addon.hover', {});
  const request = await call('addon.hover', {request: true});
  const widgets = await call('addon.widgets', {});
  const row = key => widgets.rows.find(entry => entry.key === key) || {lines: []};
  const parts = {search: searched.rows.includes('water') && !searched.rows.includes('lava'),
    selector: hasLineWith(selector.lines, 'Water'), request: hasLineWith(request.lines, 'Water'),
    tankInternal: hasLineWith(row('ec-tank-INTERNAL-water').lines, 'Water'),
    tankNorth: hasLineWith(row('ec-tank-NORTH-water').lines, 'Water'), slot: hasLineWith(row('ec-slot-water').lines, 'Water')};
  return partsExpectation('extracells', parts, {all, searched, selector, request,
    widgets: widgets.rows.filter(entry => entry.key.startsWith('ec-'))});
}

async function thaumicEnergistics() {
  await call('world.command', {command: '/tp @p 20 5 3'});
  await call('wait.ticks', {ticks: 40});
  await record('the-world', await call('addon.world', {mode: 'the'}));
  await call('wait.ticks', {ticks: 40});
  await record('the-open', await call('addon.world', {mode: 'the', open: true}));
  await call('wait.ticks', {ticks: 40});
  const all = await call('addon.ui', {query: ''});
  // The terminal also matches tooltips, which carry the layer-1 line, so the name predicate decides the search part.
  const searched = await call('addon.ui', {query: 'diamond', nameQuery: 'diamond'});
  await call('addon.ui', {query: ''});
  await call('screen.close').catch(() => {});
  const essentia = await call('pack.item', {item: 'thaumicenergistics:dummy_aspect', nbt: '{aspect:"aqua"}'});
  const parts = {search: searched.nameMatches.includes('minecraft:diamond') && !searched.nameMatches.includes('minecraft:apple'),
    essentia: hasLineWith(essentia.tooltip.slice(1), 'Water')};
  return partsExpectation('thaumicenergistics', parts, {all, searched, essentia: {name: essentia.nativeName, tooltip: essentia.tooltip}});
}

const englishNames = async keys => {
  const observed = await call('probe.coreItem', {keys, languages: ['en_us']});
  return Object.fromEntries(keys.map(key => [key, plain(observed.keys[key]?.dictionary?.en_us ?? '')]));
};
const keyRows = state => state.visible.filter(row => row.class === 'KeyEntry');

async function controlling(provider) {
  await call('controlling.open', {provider});
  await call('wait.ticks', {ticks: 5});
  const query = async (text, extra = {}) => {
    await call('controlling.ui', {query: text, ...extra});
    await call('wait.ticks', {ticks: 3});
    return call('controlling.observe');
  };
  const english = await englishNames(['key.jump', 'key.categories.movement']);
  const all = await query('');
  const jump = keyRows(all).find(row => row.key === 'key.jump');
  const name = await query(english['key.jump'].toLowerCase());
  const category = await query(english['key.categories.movement'].toLowerCase(), {boxSearchCategory: true});
  const categories = [...new Set(keyRows(all).map(row => row.category))];
  const categoryNames = (await call('probe.coreItem', {keys: categories, languages: ['en_us']})).keys;
  const word = english['key.categories.movement'].toLowerCase();
  const movement = keyRows(all).filter(row => {
    const name = categoryNames[row.category];
    return [name.standard, name.dictionary.en_us].some(value => lower(value).includes(word));
  }).map(row => row.key);
  await query('', {boxSearchCategory: true});
  const shownHas = (text, word) => lower(text).includes(word.toLowerCase());
  const parts = {
    name: keyRows(name).some(row => row.key === 'key.jump') && !keyRows(name).some(row => row.key === 'key.attack'),
    category: movement.length > 0 && movement.every(key => keyRows(category).some(row => row.key === key))
      && keyRows(category).every(row => movement.includes(row.key)),
  };
  const valid = Boolean(jump) && english['key.jump'] && !shownHas(jump.label, english['key.jump']);
  const result = partsExpectation(provider, parts, {english, jumpLabel: jump?.label, all: keyRows(all).length,
    name: keyRows(name).map(row => row.key), category: keyRows(category).map(row => row.key), boxes: [category.boxSearchCategory, category.boxSearchKey]});
  result.pass = result.pass && valid;
  return result;
}

async function projecte() {
  await call('world.command', {command: '/tp @p 70 5 3'});
  await call('wait.ticks', {ticks: 60});
  const server = await call('pe.world', {prepare: true});
  for (let i = 0; i < 100; i++) {
    const synced = await call('pe.observe');
    if (synced.provider.knowledge.length === server.provider.knowledge.length) break;
    await call('wait.ticks', {ticks: 3});
  }
  await call('pe.world', {open: true});
  for (let i = 0; i < 100; i++) { if ((await call('status')).screen?.endsWith('.GUITransmutation')) break; await call('wait.ticks', {ticks: 3}); }
  const outputs = state => state.outputs.filter(row => !row.empty).map(row => row.key);
  const all = await call('pe.ui', {query: ''});
  const english = (await englishNames(['item.diamond.name']))['item.diamond.name'];
  const searched = await call('pe.ui', {query: english.toLowerCase(), predicate: 'minecraft:diamond'});
  const control = await call('pe.ui', {predicate: 'minecraft:iron_ingot'});
  await call('pe.ui', {query: ''});
  const parts = {output: outputs(searched).includes('minecraft:diamond:0') && !outputs(searched).includes('minecraft:iron_ingot:0'),
    predicate: searched.predicate === true};
  const result = partsExpectation('projecte', parts, {english, knowledge: all.knowledge.length, outputs: outputs(searched),
    allOutputs: outputs(all), control: control.predicate});
  result.pass = result.pass && control.predicate === false && all.knowledge.length > 0;
  return result;
}

async function integratedTerminals() {
  const item = 'minecraft:itemstack', fluid = 'minecraft:fluidstack';
  const view = (state, key, kind = 'filtered') => state.tabs.find(tab => tab.key === key)?.[kind].find(entry => entry.channel === -1)?.rows || [];
  await call('world.command', {command: '/tp @p 80 5 3'});
  await call('wait.ticks', {ticks: 60});
  await call('it.world', {prepare: true});
  let ready = null;
  for (let i = 0; i < 100; i++) {
    ready = await call('it.world');
    if (ready.isInitialized && !ready.isCrashed && ready.states.every(state => state.valid && state.network)) break;
    await call('wait.ticks', {ticks: 5});
  }
  await call('wait.ticks', {ticks: 10});
  await call('it.world', {open: true});
  for (let i = 0; i < 100; i++) { if ((await call('status')).screen?.endsWith('.GuiTerminalStorage')) break; await call('wait.ticks', {ticks: 3}); }
  const selectTab = async key => {
    const state = await call('it.observe');
    for (let index = 0; index < state.tabs.filter(tab => tab.enabled === 'true').length; index++) {
      const selected = await call('it.ui', {tab: index});
      if (selected.tab === key) return selected;
    }
    throw new Error('terminal tab unavailable: ' + key);
  };
  await selectTab(item);
  let initial = null;
  for (let i = 0; i < 100; i++) {
    await call('it.ui', {channel: -1, query: '', prime: true});
    initial = await call('it.observe');
    if (view(initial, item, 'views').length === 96 && view(initial, fluid, 'views').length === 2) break;
    await call('wait.ticks', {ticks: 5});
  }
  const rows = view(initial, item, 'views');
  const english = await englishNames([...new Set(rows.map(row => row.nameKey))]);
  const candidates = rows.filter(row => english[row.nameKey] && !lower(row.nativeName).includes(english[row.nameKey].toLowerCase()));
  const target = candidates.find(row => rows.filter(other => english[other.nameKey]?.toLowerCase().includes(english[row.nameKey].toLowerCase())).length === 1);
  if (!target) return {integration: 'integratedterminals', pass: false, error: 'no item with a distinct en_us name', rows: rows.length};
  const itemQuery = english[target.nameKey].toLowerCase();
  await call('it.ui', {query: itemQuery});
  await call('wait.ticks', {ticks: 5});
  const itemSearch = await call('it.observe');
  await call('it.ui', {query: ''});
  await selectTab(fluid);
  const fluidQuery = (await englishNames(['tile.water.name']))['tile.water.name'].toLowerCase();
  await call('it.ui', {channel: -1, query: fluidQuery});
  await call('wait.ticks', {ticks: 5});
  const fluidSearch = await call('it.observe');
  await call('it.ui', {query: ''});
  const itemKeys = view(itemSearch, item).map(row => row.key), fluidKeys = view(fluidSearch, fluid).map(row => row.key);
  const parts = {item: itemKeys.includes(target.key) && itemKeys.length < rows.length,
    fluid: fluidKeys.includes('water') && !fluidKeys.includes('lava')};
  return partsExpectation('integratedterminals', parts, {ready, target, itemQuery, itemKeys, fluidQuery, fluidKeys,
    native: view(fluidSearch, fluid, 'views').map(row => row.nativeName)});
}

async function fluidGui(kind) {
  await call('integration.widget.open', {kind, fluid: 'water'});
  await call('wait.ticks', {ticks: 15});
  const state = await call('integration.widget.observe');
  const widget = state.widgets.find(row => row.key === (kind === 'mui' ? 'slot' : 'tank'));
  const english = (await englishNames(['tile.water.name']))['tile.water.name'];
  const render = await call('screen.render', {name: `pt112-fluid-${kind}-${config.attempt}-${Date.now()}.png`, x: widget.x, y: widget.y,
    nativeEvents: true, requireTooltip: true, frames: 3}, 120000);
  const lines = render.lines.map(plain);
  const shown = widget.fluid?.nativeName;
  const result = expectation(kind === 'mui' ? 'modularui' : 'gtceu', hasLineWith(render.lines, english), {english, shown, lines, events: render.tooltipEvents, path: render.path});
  result.pass = result.pass && lines.some(line => line === plain(shown)) && plain(shown) !== english;
  return result;
}

async function health(world, label) {
  const whyResult = await why(label, config.languages.filter(code => code !== world.language));
  const {active, expected} = await call('probe.integrations');
  const missing = [...new Set([...expected, ...config.slot.expectedIntegrations])].filter(id => !active.includes(id));
  const missingMods = config.slot.expectedMods.filter(id => !hasMod(world, id));
  return {why: whyResult, active, missing, missingMods, pass: whyResult.pass && !missing.length && !missingMods.length};
}

async function hud(world) {
  const keys = {stone: 'tile.stone.stone.name', water: 'tile.water.name', pig: 'entity.Pig.name'};
  const probe = await call('probe.coreItem', {keys: Object.values(keys), languages: config.languages});
  return hudCheck(world, Object.fromEntries(Object.entries(keys).map(([target, key]) => [target, probe.keys[key]])), world.language);
}

async function viewer(world) {
  const rows = [];
  async function query(text, filterId, match, negative = false) {
    const found = await call('jei.search', {query: text, filterId});
    const hits = found.rows.filter(match);
    rows.push({query: text, count: found.count, samples: hits.slice(0, 3), pass: negative ? hits.length === 0 : hits.length > 0});
  }
  async function booksAndDrawers() {
    const book = row => row.id === 'minecraft:enchanted_book' && (!config.slot.extraModes.includes('hei-low-memory')
      || row.type === 'net.minecraft.enchantment.EnchantmentData');
    await query('book', 'minecraft:enchanted_book', book);
    await query('silk touch', 'minecraft:enchanted_book', row => book(row) &&
      (row.enchantment === 'minecraft:silk_touch' || /id:33s|minecraft:silk_touch/.test(row.nbt)));
    await query('drawer', 'storagedrawers:', row => row.id.startsWith('storagedrawers:'));
  }
  try {
    if (config.slot.extraModes.includes('hei-low-memory')) {
      const observed = await call('jei.observe');
      const index = observed.indexes.find(field => field.field === 'elementSearch');
      rows.push({index, mode: config.mode, pass: Boolean(index) &&
        index.class.endsWith('.ElementSearchLowMem') === (config.mode === 'hei-low-memory')});
    }
    for (const [word, id] of [['stone','minecraft:stone'], ['iron ingot','minecraft:iron_ingot']])
      await query(word, id, row => row.id === id);
    await query('potion of swiftness', 'minecraft:potion', row => /swiftness/.test(row.nbt));
    await booksAndDrawers();
    const alternate = world.language === 'zh_tw' ? 'zh_cn' : 'zh_tw';
    await call('language.set', {language: alternate}, 600000);
    await waitFor(state => state.world && state.player && state.language === alternate, 90000, 'Language switch');
    await booksAndDrawers();
    if (config.mode === 'hei-low-memory') {
      await query('@silk', 'minecraft:enchanted_book', row => row.id === 'minecraft:enchanted_book', true);
      await query('@minecraft iron ingot', 'minecraft:iron_ingot', row => row.id === 'minecraft:iron_ingot');
      await call('wait.ticks', {ticks: 100}, 30000);
      const state = await call('status', {}, 10000);
      rows.push({worldAlive: true, pass: Boolean(state.world && state.player)});
    }
  } finally {
    await call('language.set', {language: world.language}, 600000);
    await call('jei.search', {query: ''});
  }
  return {rows, pass: rows.every(row => row.pass)};
}

async function inheritedTerminal(mode) {
  await call('addon.inherited.world', {mode});
  await call('wait.ticks', {ticks: 60});
  if (mode === 'wct' || mode === 'fcWireless') {
    const linked = await call('addon.inherited.world', {mode, action: 'link'});
    if (!linked.charged || !linked.sameGrid) return {pass: false, linked};
    await call('wait.ticks', {ticks: 20});
  }
  if (mode === 'wct') await call('addon.inherited.open');
  else await call('addon.inherited.world', {mode, action: 'open'});
  await call('wait.ticks', {ticks: 20});
  await call('addon.inherited.ui', {focused: true});
  await call('input.key', {key: 14, repeat: 64});
  await call('input.type', {text: 'diamond'});
  await call('wait.ticks', {ticks: 5});
  const view = await call('addon.inherited.ui');
  const expected = ['minecraft:diamond','minecraft:diamond_block','minecraft:diamond_ore'];
  const found = ids(view.rows);
  return {found, pass: expected.every(id => found.includes(id)) && found.length === expected.length};
}

async function storage(world) {
  const checks = {};
  const probes = [
    ['appliedenergistics2', 'ae2', () => ae2(world)], ['appliedenergistics2', 'aeLabels', aeLabels],
    ['appliedenergistics2', 'aeFluid', aeFluid], ['mekeng', 'mekanismenergistics', mekeng],
    ['ae2fc', 'ae2fc', () => fluidCrafting(world)], ['extracells', 'extracells', extraCells],
    ['thaumicenergistics', 'thaumicenergistics', thaumicEnergistics], ['projecte', 'projecte', projecte],
    ['integratedterminals', 'integratedterminals', integratedTerminals], ['refinedstorage', 'rs', rs],
  ];
  for (const [mod, name, probe] of probes) if (hasMod(world, mod)) await step(checks, name, probe);
  if (['threng', 'neenergistics', 'betterp2p'].some(id => hasMod(world, id)))
    await step(checks, 'addonSearch', () => addonSearch(world));
  for (const [mod, modes] of [['wct',['wct']], ['ae2exttable',['ext']], ['ae2fc',['fc','fcExpanded','fcWireless']]])
    if (hasMod(world, mod)) for (const mode of modes) await step(checks, mode, () => inheritedTerminal(mode));
  return {checks, pass: Object.keys(checks).length > 0 && Object.values(checks).every(check => check.pass)};
}

async function keys(world) {
  const checks = {};
  for (const provider of ['controlling', 'endermodpacktweaks'])
    if (hasMod(world, provider)) await step(checks, provider, () => controlling(provider));
  return {checks, pass: Object.keys(checks).length > 0 && Object.values(checks).every(check => check.pass)};
}

async function containerItems(world) {
  const {item, metadata, fluid, fluidName, name} = config.slot.container;
  const shift = item === 'thermalexpansion:tank';
  const empty = await call('pack.item', {item, metadata, ...(shift ? {nbt: '{Level:0b}'} : {}), shift});
  const filled = await call('pack.item', {item, metadata, shift, nbt: '{Fluid:{FluidName:"' + fluid + '",Amount:1000}}'});
  const hover = await call('screen.render', {name: 'pt112-filled-' + Date.now() + '.png', x: filled.x, y: filled.y,
    nativeEvents: true, requireTooltip: true, frames: 3, shift});
  const retained = await call('pack.item', {shift});
  const drum = hasMod(world, 'gregtech') ? await call('pack.item', {item: 'gregtech:machine', metadata: 1611,
    nbt: '{Fluid:{FluidName:"water",Amount:1000}}'}) : null;
  const bucket = await call('pack.item', {item: 'minecraft:water_bucket'});
  const base = name || plain(empty.tooltip[1]);
  const correct = [filled, empty, bucket].every(stack => stack.unchanged && plain(stack.tooltip[0]) === plain(stack.nativeName));
  const itemsPass = correct && filled.serialized === retained.serialized && filled.stackIdentity === retained.stackIdentity
    && hover.lines.map(plain).includes(base + ' (' + fluidName + ')')
    && (!drum || (drum.unchanged && drum.tooltip.some(line => plain(line) === 'Bronze Drum (Water)'))) && base && plain(filled.tooltip[1]) === base + ' (' + fluidName + ')'
    && filled.tooltip.slice(2).some(line => plain(line).length > 0) && plain(empty.tooltip[1]) === base
    && plain(bucket.tooltip[1]) === 'Water Bucket';
  return {empty, filled, hover, retained, drum, bucket, itemsPass, pass: Boolean(itemsPass)};
}

async function containers(world, storageResult, items) {
  const widgets = {};
  if (hasMod(world, 'modularui')) await step(widgets, 'mui', () => fluidGui('mui'));
  if (hasMod(world, 'gregtech')) await step(widgets, 'gt', () => fluidGui('gt'));
  if (hasMod(world, 'appliedenergistics2')) widgets.ae = storageResult.checks?.aeFluid;
  return {...items, widgets, pass: Boolean(items.pass && Object.keys(widgets).length &&
    Object.values(widgets).every(widget => widget?.pass))};
}

async function coverage() {
  const probe = await call('probe.coverage', {classes: 2147483647, samples: 1}, 1800000);
  await record('coverage', probe);
  return {share: probe.share, stacks: probe.stacks, errors: probe.errors,
    pass: probe.stacks > 0 && !probe.sourceError && !Object.keys(probe.errors).length};
}

let owned = false;
try {
  await waitFor(state => state.screen && !state.world && /GuiMainMenu|GuiCustom|MainMenu/.test(state.screen), 2400000, 'Main menu');
  owned = true;
  await call('world.create', {name: config.worldName});
  const world = await waitFor(state => state.world && state.player, 1200000, 'World readiness');
  await record('status-world', world);
  if (world.screen) await call('screen.close');
  await record('game-settings', await call('pack.setup'));
  const results = {};
  await step(results, 'health', () => health(world, 'start'));
  await step(results, 'hud', () => hud(world));
  const itemProbes = {};
  await step(itemProbes, 'containerItems', () => containerItems(world));
  await step(results, 'viewer', () => viewer(world));
  await step(results, 'storage', () => storage(world));
  await step(results, 'keys', () => keys(world));
  await step(results, 'containers', () => containers(world, results.storage, itemProbes.containerItems));
  await step(results, 'coverage', coverage);
  const finalHealth = await health(world, 'end').catch(error => ({pass: false, error: String(error.message || error)}));
  results.health.final = finalHealth;
  results.health.pass &&= finalHealth.pass;
  const failures = Object.keys(results).filter(key => !results[key].pass);
  await record('summary', {...results, failures, pass: failures.length === 0});
  if (failures.length) process.exitCode = 1;
} finally {
  if (owned) {
    await record('before-quit', {at: new Date().toISOString()});
    await call('quit', {}, 10000).catch(() => {});
  }
  bridge?.close();
}
