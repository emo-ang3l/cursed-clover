const fs = require('fs');
const files = {
    calm: 'leprechaun_calm_mouth.bbmodel',
    feral: 'leprechaun_feral_mouth.bbmodel',
    crawler: 'leprechaun_phase2.bbmodel',
    jester: 'leprechaun_jester.bbmodel',
    seer: 'moira.bbmodel'
};
for (const [name, file] of Object.entries(files)) {
    const model = JSON.parse(fs.readFileSync(file, 'utf8'));
    const groups = new Map(model.groups.map(group => [group.uuid, group]));
    const elements = new Map(model.elements.map(element => [element.uuid, element]));
    function bone(node) {
        const group = groups.get(node.uuid);
        const clips = {};
        for (const animation of model.animations) {
            const tracks = {};
            for (const frame of animation.animators[group.uuid]?.keyframes || []) {
                const {x, y, z} = frame.data_points[0];
                (tracks[frame.channel] ??= []).push([frame.time, +x, +y, +z]);
            }
            for (const track of Object.values(tracks)) track.sort((a, b) => a[0] - b[0]);
            clips[animation.name] = tracks;
        }
        return {
            pivot: group.origin,
            cubes: node.children.filter(child => typeof child === 'string').map(uuid => {
                const element = elements.get(uuid);
                return {from: element.from, to: element.to, pivot: element.origin,
                    rot: element.rotation || [0, 0, 0],
                    uv: ['north', 'south', 'west', 'east', 'up', 'down'].map(face => element.faces[face].uv)};
            }),
            children: node.children.filter(child => typeof child === 'object').map(bone),
            clips
        };
    }
    const rig = {root: bone(model.outliner[0]), lengths: Object.fromEntries(model.animations.map(a => [a.name, a.length]))};
    if (JSON.stringify(rig).includes('null')) throw new Error('Invalid rig in ' + file);
    fs.writeFileSync('src/main/resources/assets/clover/rig/' + name + '.json', JSON.stringify(rig));
    console.log('Exported ' + name);
}
