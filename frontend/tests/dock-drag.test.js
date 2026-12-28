import test from 'node:test'
import assert from 'node:assert/strict'
import { ref } from 'vue'
import { dockPosition, useDockDrag } from '../src/utils/useDockDrag.js'

function gesture() {
  const commits = []
  const dock = useDockDrag(ref(0), ref(5), index => commits.push(index))
  const currentTarget = {
    getBoundingClientRect: () => ({ left: 20, top: 800, bottom: 868, width: 350 }),
    setPointerCapture() {}
  }
  const point = (x, y = 827, id = 1) => ({
    currentTarget, pointerId: id, isPrimary: true, button: 0, clientX: x, clientY: y
  })
  dock.down(point(55))
  return { dock, commits, point }
}

test('吸附不改变五个入口的点击边界，窄屏与平板都落在图标中心', () => {
  for (const width of [276, 331, 346, 496, 520]) {
    for (let i = 0; i < 5; i++) {
      const pos = part => dockPosition(16 + (i + part) * width / 5, 16, width, 5)
      assert.ok(Math.abs(pos(0.5) - i) < 0.0001)
      assert.equal(Math.round(pos(0.01)), i)
      assert.equal(Math.round(pos(0.99)), i)
    }
    assert.equal(dockPosition(-1, 16, width, 5), 0)
    assert.equal(dockPosition(width + 100, 16, width, 5), 4)
  }
})

test('横滑经过训练只预览，松开只提交最终入口并拦截合成点击', () => {
  const { dock, commits, point } = gesture()
  dock.move(point(195))
  assert.equal(dock.highlighted.value, 2)
  assert.deepEqual(commits, [])
  dock.release(point(270))
  assert.deepEqual(commits, [3])
  assert.equal(dock.tracking.value, false)
  let prevented = 0
  const click = { detail: 1, preventDefault() { prevented++ }, stopPropagation() {} }
  dock.guardClick({ ...click, detail: 0 })
  assert.equal(prevented, 0)
  dock.guardClick(click)
  dock.guardClick(click)
  assert.equal(prevented, 1)
})

test('轻点保持浏览器默认链接行为，纵向滚动和移出底栏都取消预选', () => {
  const { dock, commits, point } = gesture()
  dock.move(point(58))
  dock.release(point(58))
  dock.guardClick({ detail: 1, preventDefault: () => assert.fail('tap blocked') })
  dock.down(point(55))
  dock.move(point(58, 807))
  dock.release(point(178))
  dock.down(point(55))
  dock.move(point(187))
  dock.release(point(187, 712))
  assert.deepEqual(commits, [])
  assert.equal(dock.highlighted.value, 0)
})

test('其他触点无法提交，系统中断会让浮标归位', () => {
  const { dock, commits, point } = gesture()
  dock.move(point(320))
  assert.equal(dock.highlighted.value, 4)
  dock.release(point(320, 827, 2))
  dock.cancel()
  dock.release(point(320))
  assert.deepEqual(commits, [])
  assert.equal(dock.position.value, 0)
})
