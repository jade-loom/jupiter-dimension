const { mkdirSync, writeFileSync } = require('node:fs');
const { dirname, join } = require('node:path');
const { gzipSync } = require('node:zlib');

const DECK = 11;
const CX = 26;
const CZ = 19;
const voxels = new Map();
let bounds;

function put(x, y, z, block, properties, data) {
  const [width, height, depth] = bounds;
  if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= depth) {
    throw new RangeError(`Block outside the template at ${x},${y},${z}`);
  }
  voxels.set((y * depth + z) * width + x, { x, y, z, block, properties, data });
}

function fill(x1, y1, z1, x2, y2, z2, block, properties) {
  for (let y = y1; y <= y2; y++) {
    for (let z = z1; z <= z2; z++) {
      for (let x = x1; x <= x2; x++) put(x, y, z, block, properties);
    }
  }
}

function pillar(x, z, top) {
  fill(x - 1, 5, z - 1, x + 1, 12, z + 1, 'polished_blackstone_bricks');
  fill(x - 1, 13, z - 1, x + 1, 13, z + 1, 'chiseled_polished_blackstone');
  fill(x, 14, z, x, top - 3, z, 'polished_basalt', { axis: 'y' });
  put(x, top - 2, z, 'oxidized_cut_copper');
  put(x, top - 1, z, 'sea_lantern');
  put(x, top, z, 'polished_blackstone_slab', { type: 'bottom', waterlogged: 'false' });
}

function makeDeck() {
  const [width, , depth] = bounds;
  for (let z = 0; z < depth; z++) {
    for (let x = 0; x < width; x++) {
      const along = (x - CX) / 25.7;
      const across = (z - CZ) / 18.8;
      const radius = Math.hypot(along, across);
      if (radius > 1) continue;

      const angle = Math.atan2(across, along);
      const spiral = (radius * 4.45 - angle / Math.PI * 0.63 + 4) % 1;
      const grain = (x * 19 + z * 29) % 37;
      const foundation = radius < 0.76 ? 'blackstone' : 'polished_blackstone_bricks';
      fill(x, 7, z, x, DECK - 1, z, foundation);
      fill(x, DECK + 1, z, x, 20, z, 'air');

      let surface = 'black_concrete';
      if (radius < 0.19) surface = grain < 2 ? 'crying_obsidian' : 'obsidian';
      else if (radius < 0.26) surface = 'polished_blackstone';
      else if (spiral < 0.1) surface = grain < 4 ? 'oxidized_cut_copper' : 'smooth_basalt';
      else if (spiral < 0.23) surface = 'polished_blackstone_bricks';
      else if (grain < 5) surface = 'blackstone';
      if (radius > 0.92) surface = grain < 3 ? 'gilded_blackstone' : 'polished_blackstone_bricks';
      put(x, DECK, z, surface);

      const entrance = (z < 5 || z > 33) && Math.abs(x - CX) <= 3;
      if (radius > 0.91 && radius < 0.98 && !entrance) {
        put(x, DECK + 1, z, 'polished_blackstone_bricks');
        if (grain > 4) put(x, DECK + 2, z, grain % 8 === 0 ? 'gilded_blackstone' : 'blackstone');
      }
      if (radius > 0.37 && radius < 0.84 && spiral > 0.04 && spiral < 0.10 && Math.abs(x - CX) > 5) {
        put(x, DECK + 1, z, 'polished_blackstone_brick_slab', { type: 'bottom', waterlogged: 'false' });
        if (grain % 11 === 0) put(x, DECK + 1, z, 'oxidized_cut_copper');
      }
    }
  }

  for (const [x, z, top] of [[11, 12, 19], [40, 26, 19], [14, 29, 17], [38, 9, 17]]) pillar(x, z, top);

  for (const z of [3, 35]) {
    for (const x of [22, 30]) {
      fill(x, 9, z, x, 15, z, 'polished_blackstone_bricks');
      put(x, 15, z, 'gilded_blackstone');
      put(x, 16, z, 'sea_lantern');
    }
    fill(23, 16, z, 29, 16, z, 'polished_blackstone_bricks');
    fill(24, 17, z, 28, 17, z, 'oxidized_cut_copper');
  }
}

function makeArchive() {
  fill(17, 3, 11, 35, 10, 26, 'polished_blackstone_bricks');
  fill(18, 5, 12, 34, 8, 25, 'air');
  fill(18, 4, 12, 34, 4, 25, 'polished_blackstone');
  fill(23, 4, 13, 29, 4, 24, 'smooth_basalt');
  for (const x of [20, 32]) {
    for (const z of [13, 18, 24]) {
      fill(x, 5, z, x, 8, z, 'chiseled_polished_blackstone');
      put(x, 8, z, 'sea_lantern');
    }
  }

  // The tinted glass in the eye of the storm looks into the archive.
  for (let z = 17; z <= 20; z++) {
    for (let x = 24; x <= 28; x++) {
      if ((x === 24 || x === 28) && (z === 17 || z === 20)) continue;
      put(x, 9, z, 'air');
      put(x, 10, z, 'air');
      put(x, 11, z, 'black_stained_glass');
    }
  }

  for (let z = 24; z <= 30; z++) {
    const stairY = 4 + z - 24;
    fill(25, stairY + 1, z, 27, Math.max(DECK + 2, stairY + 3), z, 'air');
    for (let x = 25; x <= 27; x++) {
      put(x, stairY, z, 'polished_blackstone_brick_stairs', {
        facing: 'south', half: 'bottom', shape: 'straight', waterlogged: 'false',
      });
    }
  }
  for (const x of [24, 28]) {
    fill(x, 11, 23, x, 11, 30, 'chiseled_polished_blackstone');
    fill(x, 12, 23, x, 12, 30, 'polished_blackstone_brick_slab', { type: 'bottom', waterlogged: 'false' });
  }
  put(24, 12, 30, 'sea_lantern');
  put(28, 12, 30, 'sea_lantern');

  fill(24, 4, 13, 28, 4, 15, 'gilded_blackstone');
  put(26, 5, 14, 'chest', { facing: 'south', type: 'single', waterlogged: 'false' }, {
    id: string('minecraft:chest'), LootTable: string('jupiter:chests/black_spot_vault'),
  });
  put(32, 5, 22, 'barrel', { facing: 'west', open: 'false' }, {
    id: string('minecraft:barrel'), LootTable: string('jupiter:chests/black_spot_supplies'),
  });
  for (const x of [21, 31]) {
    fill(x - 1, 5, 12, x + 1, 6, 12, 'bookshelf');
    put(x, 7, 12, 'gilded_blackstone');
  }

  lectern(21, 5, 16, 'east', 'Field Log 07', 'Surveyor Vale', [
    'The cloud bands fold into an oval here. Below them, air falls in a warm, dry column. We built around the gap so we could watch what the clouds were hiding.',
    'A golden key rested on my glove until I struck a loose tile. All three turned toward me. I think they hear the stone. Walk softly on the lower stair.',
  ]);
  lectern(31, 5, 16, 'west', 'Last Watch', 'Keeper Nera', [
    'Vale wanted to seal the eye. I moved the fragments into the vault before we closed the roof so the keys could still find their way home.',
    'If you came for the lens, take it. Leave one window uncovered. The next watch should be able to see the sky.',
  ]);
}

function lectern(x, y, z, facing, title, author, pages) {
  put(x, y, z, 'lectern', { facing, has_book: 'true', powered: 'false' }, {
    id: string('minecraft:lectern'),
    Page: int(0),
    Book: compound({
      id: string('minecraft:written_book'),
      count: int(1),
      components: compound({
        'minecraft:written_book_content': compound({
          title: compound({ raw: string(title) }),
          author: string(author),
          generation: int(0),
          pages: list(10, pages.map(text => compound({ raw: string(JSON.stringify({ text })) }))),
          resolved: byte(1),
        }),
      }),
    }),
  });
}

function putChest(x, y, z, facing, table) {
  put(x, y, z, 'chest', { facing, type: 'single', waterlogged: 'false' }, {
    id: string('minecraft:chest'), LootTable: string(`jupiter:chests/${table}`),
  });
}

function ellipseYard(level, centerX, centerZ, base, surface, accent) {
  for (let z = 0; z <= centerZ * 2; z++) {
    for (let x = 0; x <= centerX * 2; x++) {
      const radius = Math.hypot((x - centerX) / centerX, (z - centerZ) / centerZ);
      if (radius > 1) continue;
      fill(x, level - 4, z, x, level - 1, z, base);
      put(x, level, z, radius > 0.88 ? accent : surface);
      fill(x, level + 1, z, x, level + 8, z, 'air');
    }
  }
}

function listeningPost() {
  ellipseYard(6, 15, 12, 'blackstone', 'polished_tuff', 'oxidized_cut_copper');
  fill(8, 6, 4, 22, 11, 16, 'polished_blackstone_bricks');
  fill(9, 7, 5, 21, 10, 15, 'air');
  fill(13, 7, 16, 17, 9, 16, 'air');
  fill(13, 10, 16, 17, 10, 16, 'oxidized_cut_copper');
  fill(10, 6, 6, 20, 6, 14, 'chiseled_tuff');
  fill(14, 6, 13, 16, 6, 21, 'smooth_basalt');
  fill(9, 11, 5, 21, 11, 15, 'waxed_weathered_cut_copper');
  for (const x of [8, 22]) {
    for (const z of [4, 16]) {
      fill(x, 6, z, x, 12, z, 'polished_basalt', { axis: 'y' });
      put(x, 12, z, 'copper_bulb', { lit: 'true', powered: 'false' });
    }
  }
  for (const z of [8, 12]) {
    put(8, 9, z, 'cyan_stained_glass');
    put(22, 9, z, 'cyan_stained_glass');
    put(8, 8, z, 'cyan_stained_glass');
    put(22, 8, z, 'cyan_stained_glass');
  }
  fill(13, 12, 9, 17, 12, 11, 'polished_tuff');
  fill(15, 13, 10, 15, 16, 10, 'cut_copper');
  put(15, 17, 10, 'lightning_rod', { facing: 'up', powered: 'false', waterlogged: 'false' });
  for (const x of [5, 25]) {
    fill(x, 5, 10, x, 10, 10, 'polished_basalt', { axis: 'y' });
    put(x, 11, 10, 'oxidized_cut_copper');
    put(x, 12, 10, 'lightning_rod', { facing: 'up', powered: 'false', waterlogged: 'false' });
  }
  for (const x of [12, 18]) {
    put(x, 7, 19, 'polished_blackstone_brick_wall');
    put(x, 8, 19, 'soul_lantern', { hanging: 'false', waterlogged: 'false' });
  }
  put(15, 7, 7, 'calibrated_sculk_sensor', {
    facing: 'south', power: '0', sculk_sensor_phase: 'inactive', waterlogged: 'false',
  });
  putChest(19, 7, 7, 'south', 'listening_post');
  lectern(11, 7, 7, 'south', 'Tuning Notes', 'Surveyor Vale', [
    'Nera asked me to measure the silence around the Black Spot. I planted three copper masts here. A footstep drew a small tremor. A pickaxe strike swallowed the readout.',
    'The keys followed the strongest sound. That is how they found us in the archive. If you see a lamp burning south of the cloud bands, Nera has left a cache there for the next expedition.',
  ]);
}

function lanternRefuge() {
  ellipseYard(7, 14, 13, 'red_sandstone', 'smooth_red_sandstone', 'orange_terracotta');
  fill(5, 7, 4, 23, 12, 20, 'cut_red_sandstone');
  fill(6, 8, 5, 22, 11, 19, 'air');
  fill(12, 8, 20, 16, 10, 20, 'air');
  fill(12, 7, 15, 16, 7, 24, 'polished_blackstone');
  fill(7, 13, 6, 21, 13, 18, 'waxed_exposed_cut_copper');
  fill(9, 14, 8, 19, 14, 16, 'waxed_weathered_cut_copper');
  fill(11, 15, 10, 17, 15, 14, 'waxed_oxidized_cut_copper');
  fill(13, 13, 11, 15, 16, 13, 'cut_red_sandstone');
  fill(13, 17, 11, 15, 17, 13, 'yellow_stained_glass');
  put(14, 17, 12, 'shroomlight');
  fill(13, 18, 11, 15, 18, 13, 'waxed_cut_copper_slab', { type: 'bottom', waterlogged: 'false' });
  for (const x of [5, 23]) {
    fill(x, 9, 8, x, 10, 10, 'yellow_stained_glass');
    fill(x, 9, 14, x, 10, 16, 'yellow_stained_glass');
  }
  for (const x of [8, 20]) {
    for (const z of [7, 17]) {
      fill(x, 8, z, x, 10, z, 'chiseled_red_sandstone');
      put(x, 11, z, 'lantern', { hanging: 'true', waterlogged: 'false' });
    }
  }
  for (const x of [11, 17]) {
    fill(x, 8, 22, x, 9, 22, 'red_sandstone_wall');
    put(x, 10, 22, 'lantern', { hanging: 'false', waterlogged: 'false' });
  }
  fill(7, 8, 10, 7, 8, 14, 'polished_blackstone_brick_stairs', {
    facing: 'west', half: 'bottom', shape: 'straight', waterlogged: 'false',
  });
  fill(9, 8, 5, 12, 9, 5, 'bookshelf');
  put(21, 8, 9, 'crafting_table');
  putChest(20, 8, 9, 'south', 'lantern_refuge');
  lectern(10, 8, 8, 'east', 'The Lamp Ledger', 'Keeper Nera', [
    'Vale is still listening at the copper masts. I keep this lamp lit in case the keys follow the dark bands home. When one drifts through the window, I leave the workbench alone.',
    'The spare atlas is in the cupboard. Its face tracks the cloud bands. Turn it slowly, then touch the dark oval to go back to the observatory. The vault is still below the lit stair.',
  ]);
}

// Encode Java Edition's big-endian structure NBT without external packages.
const byte = value => ({ type: 1, value });
const int = value => ({ type: 3, value });
const string = value => ({ type: 8, value });
const list = (entryType, value) => ({ type: 9, entryType, value });
const compound = value => ({ type: 10, value });

function intBytes(value) {
  const bytes = Buffer.alloc(4);
  bytes.writeInt32BE(value);
  return bytes;
}

function stringBytes(value) {
  const text = Buffer.from(value, 'utf8');
  const length = Buffer.alloc(2);
  length.writeUInt16BE(text.length);
  return Buffer.concat([length, text]);
}

function encode(tag) {
  switch (tag.type) {
    case 1: return Buffer.from([tag.value]);
    case 3: return intBytes(tag.value);
    case 8: return stringBytes(tag.value);
    case 9: return Buffer.concat([
      Buffer.from([tag.entryType]), intBytes(tag.value.length), ...tag.value.map(encode),
    ]);
    case 10: return Buffer.concat([
      ...Object.entries(tag.value).flatMap(([name, value]) => [
        Buffer.from([value.type]), stringBytes(name), encode(value),
      ]),
      Buffer.from([0]),
    ]);
    default: throw new Error(`Unsupported NBT tag ${tag.type}`);
  }
}

function structure() {
  const palette = [];
  const states = new Map();
  const blocks = [...voxels.values()].sort((a, b) => a.y - b.y || a.z - b.z || a.x - b.x)
    .map(({ x, y, z, block, properties, data }) => {
      const key = JSON.stringify([block, properties]);
      if (!states.has(key)) {
        const state = { Name: string(`minecraft:${block}`) };
        if (properties) {
          state.Properties = compound(Object.fromEntries(
            Object.entries(properties).map(([name, value]) => [name, string(value)]),
          ));
        }
        states.set(key, palette.length);
        palette.push(compound(state));
      }
      const entry = { pos: list(3, [x, y, z].map(int)), state: int(states.get(key)) };
      if (data) entry.nbt = compound(data);
      return compound(entry);
    });

  return compound({
    DataVersion: int(3955),
    size: list(3, bounds.map(int)),
    palette: list(10, palette),
    blocks: list(10, blocks),
    entities: list(10, []),
  });
}

function writeTemplate(name, size, build) {
  bounds = size;
  voxels.clear();
  build();
  const output = join(__dirname, `../src/main/resources/data/jupiter/structure/${name}.nbt`);
  mkdirSync(dirname(output), { recursive: true });
  writeFileSync(output, gzipSync(Buffer.concat([Buffer.from([10, 0, 0]), encode(structure())])));
  console.log(`Wrote ${voxels.size} template entries to ${output}`);
}

writeTemplate('black_spot', [53, 24, 39], () => {
  makeDeck();
  makeArchive();
});
writeTemplate('listening_post', [31, 19, 25], listeningPost);
writeTemplate('lantern_refuge', [29, 21, 27], lanternRefuge);
