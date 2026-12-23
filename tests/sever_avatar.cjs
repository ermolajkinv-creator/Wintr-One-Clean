// node tests/sever_avatar.cjs [path to generated sever/media.js]
const fs = require('node:fs')
const path = require('node:path')
const vm = require('node:vm')
const assert = require('node:assert/strict')
const root = path.join(__dirname, '../app/src/main')
const source = fs.readFileSync(process.argv[2] || path.join(root, 'legacy/Sever.html'), 'utf8')
const begin = source.indexOf('console.warn(\'Scripts "build/three.js"')
assert.ok(begin >= 0)
const end = source.indexOf('</script>', begin)
const context = vm.createContext({console})
vm.runInContext(source.slice(begin, end < 0 ? undefined : end), context)
for (const name of ['face','avatar','wardance','terranova']) {
    vm.runInContext(fs.readFileSync(path.join(root, 'assets/sever/'+name+'.js'), 'utf8'), context)
}
const api = vm.runInContext('Expedition', context)
for (const [i, [,entries]] of api.options.entries()) {
    const cfg = api.decode(api.standard)
    for (let j = 0; j < entries.length; j++) {
        cfg[i] = j
        const packed = api.encode(cfg)
        assert.ok(api.valid(packed))
        assert.deepEqual(api.decode(packed), cfg)
    }
}
for (const lite of [true,false]) {
    const player = api.create(api.standard, lite)
    const mesh = player.children[0]
    assert.equal(mesh.isSkinnedMesh, true)
    assert.ok(mesh.geometry.attributes.position.count < 15000)
    const point = new context.THREE.Vector3()
    let last = 0, jumps = 0
    for (let i=0; i<=450; i++) {
        player.pose(0,0,0,i/30)
        player.updateMatrixWorld(true)
        mesh.skeleton.update()
        assert.ok(mesh.skeleton.boneMatrices.every(Number.isFinite))
        const ankle = mesh.skeleton.bones[5].getWorldPosition(point)
        if (ankle.y > .38 && last <= .38) jumps++
        last = ankle.y
    }
    assert.ok(jumps > 5)
    console.log('PASS',lite?'distant':'near',mesh.geometry.attributes.position.count,'vertices,',jumps,'leg lifts')
    let taps = 0
    for (let frame=0; frame<427; frame++) {
        player.pose(0,0,0,frame/25,1)
        player.updateMatrixWorld(true)
        mesh.skeleton.update()
        assert.ok(mesh.skeleton.boneMatrices.every(Number.isFinite))
        const ys = [5,11].map(i=>mesh.skeleton.bones[i].getWorldPosition(point).y)
        assert.ok(Math.abs(Math.min(...ys)-.109)<.002, 'support foot lost contact at '+frame)
        if (Math.max(...ys)>.24) taps++
    }
    assert.ok(taps>20)
    player.pose(0,0,0,-1)
    assert.equal(mesh.skeleton.bones[5].rotation.z,0)
    console.log('PASS Terranova', taps, 'frames with high steps')
    player.release()
}
