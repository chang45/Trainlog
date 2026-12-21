import { BASE_POSE } from './mannequin'

/** 在默认站姿上覆盖部分角度，写动作关键帧时更省事 */
function pose(over = {}) {
  return { ...BASE_POSE, ...over }
}

/**
 * 动作动画库。
 * keys 里的 at 是单次往返的进度（0~1），播放器会做平滑插值并循环播放。
 * 角度单位是度；rootY 为负表示整个人下沉。
 */
export const ANIMATIONS = {
  benchPress: {
    title: '杠铃卧推',
    duration: 3.6,
    props: ['bench', 'barbell'],
    camera: { yaw: 0.98, pitch: 0.2, radius: 3.5, target: [0, 0.72, -0.15] },
    muscles: { primary: ['chest'], secondary: ['arm', 'shoulder'] },
    phases: [
      [0.32, '下放'],
      [0.78, '推起'],
      [1.01, '锁肩停顿']
    ],
    keys: [
      [
        0,
        pose({
          rootRX: -90,
          rootY: 0.6,
          rootZ: 0.92,
          armLFlex: 93,
          armRFlex: 93,
          armLAbduct: 30,
          armRAbduct: 30,
          elbowL: 14,
          elbowR: 14,
          hipL: -25,
          hipR: -25,
          kneeL: 62,
          kneeR: 62,
          ankleL: 12,
          ankleR: 12,
          neckRX: 10
        })
      ],
      [
        0.48,
        pose({
          rootRX: -90,
          rootY: 0.6,
          rootZ: 0.92,
          armLFlex: 62,
          armRFlex: 62,
          armLAbduct: 32,
          armRAbduct: 32,
          elbowL: 92,
          elbowR: 92,
          hipL: -25,
          hipR: -25,
          kneeL: 62,
          kneeR: 62,
          ankleL: 12,
          ankleR: 12,
          neckRX: 10
        })
      ],
      [
        1,
        pose({
          rootRX: -90,
          rootY: 0.6,
          rootZ: 0.92,
          armLFlex: 93,
          armRFlex: 93,
          armLAbduct: 30,
          armRAbduct: 30,
          elbowL: 14,
          elbowR: 14,
          hipL: -25,
          hipR: -25,
          kneeL: 62,
          kneeR: 62,
          ankleL: 12,
          ankleR: 12,
          neckRX: 10
        })
      ]
    ]
  },

  dumbbellFly: {
    title: '哑铃飞鸟',
    duration: 3.8,
    props: ['bench', 'dumbbells'],
    camera: { yaw: 1.15, pitch: 0.26, radius: 3.6, target: [0, 0.7, -0.15] },
    muscles: { primary: ['chest'], secondary: ['shoulder'] },
    phases: [
      [0.4, '打开胸腔'],
      [0.85, '夹胸'],
      [1.01, '顶峰收缩']
    ],
    keys: [
      [
        0,
        pose({
          rootRX: -90,
          rootY: 0.6,
          rootZ: 0.92,
          armLFlex: 86,
          armRFlex: 86,
          armLAbduct: 18,
          armRAbduct: 18,
          elbowL: 22,
          elbowR: 22,
          hipL: -25,
          hipR: -25,
          kneeL: 62,
          kneeR: 62,
          neckRX: 10
        })
      ],
      [
        0.5,
        pose({
          rootRX: -90,
          rootY: 0.6,
          rootZ: 0.92,
          armLFlex: 78,
          armRFlex: 78,
          armLAbduct: 76,
          armRAbduct: 76,
          elbowL: 16,
          elbowR: 16,
          hipL: -25,
          hipR: -25,
          kneeL: 62,
          kneeR: 62,
          neckRX: 10
        })
      ],
      [
        1,
        pose({
          rootRX: -90,
          rootY: 0.6,
          rootZ: 0.92,
          armLFlex: 86,
          armRFlex: 86,
          armLAbduct: 18,
          armRAbduct: 18,
          elbowL: 22,
          elbowR: 22,
          hipL: -25,
          hipR: -25,
          kneeL: 62,
          kneeR: 62,
          neckRX: 10
        })
      ]
    ]
  },

  inclinePress: {
    title: '上斜卧推',
    duration: 3.6,
    props: ['inclineBench', 'barbell'],
    camera: { yaw: 1.0, pitch: 0.2, radius: 3.5, target: [0, 0.78, -0.1] },
    muscles: { primary: ['chest'], secondary: ['arm', 'shoulder'] },
    phases: [
      [0.42, '下放'],
      [0.86, '推起'],
      [1.01, '顶峰']
    ],
    keys: [
      [
        0,
        pose({
          rootRX: -62,
          rootY: 0.15,
          rootZ: 0.81,
          armLFlex: 92,
          armRFlex: 92,
          armLAbduct: 27,
          armRAbduct: 27,
          elbowL: 12,
          elbowR: 12,
          hipL: -25,
          hipR: -25,
          kneeL: 62,
          kneeR: 62,
          neckRX: 6
        })
      ],
      [
        0.5,
        pose({
          rootRX: -62,
          rootY: 0.15,
          rootZ: 0.81,
          armLFlex: 66,
          armRFlex: 66,
          armLAbduct: 30,
          armRAbduct: 30,
          elbowL: 95,
          elbowR: 95,
          hipL: -25,
          hipR: -25,
          kneeL: 62,
          kneeR: 62,
          neckRX: 6
        })
      ],
      [
        1,
        pose({
          rootRX: -62,
          rootY: 0.15,
          rootZ: 0.81,
          armLFlex: 92,
          armRFlex: 92,
          armLAbduct: 27,
          armRAbduct: 27,
          elbowL: 12,
          elbowR: 12,
          hipL: -25,
          hipR: -25,
          kneeL: 62,
          kneeR: 62,
          neckRX: 6
        })
      ]
    ]
  },

  pushUp: {
    title: '俯卧撑',
    duration: 3.2,
    props: [],
    camera: { yaw: 1.25, pitch: 0.24, radius: 3.6, target: [0, 0.42, 0] },
    muscles: { primary: ['chest', 'core'], secondary: ['arm', 'shoulder'] },
    phases: [
      [0.45, '下放'],
      [0.92, '撑起'],
      [1.01, '身体绷直']
    ],
    keys: [
      [
        0,
        pose({
          rootRX: 74,
          rootY: 0.05,
          rootZ: -0.88,
          armLFlex: 88,
          armRFlex: 88,
          armLAbduct: 12,
          armRAbduct: 12,
          elbowL: 6,
          elbowR: 6,
          hipL: 2,
          hipR: 2,
          kneeL: 3,
          kneeR: 3,
          ankleL: 26,
          ankleR: 26,
          neckRX: -18
        })
      ],
      [
        0.5,
        pose({
          rootRX: 70,
          rootY: -0.2,
          rootZ: -0.88,
          armLFlex: 80,
          armRFlex: 80,
          armLAbduct: 16,
          armRAbduct: 16,
          elbowL: 78,
          elbowR: 78,
          hipL: 2,
          hipR: 2,
          kneeL: 3,
          kneeR: 3,
          ankleL: 34,
          ankleR: 34,
          neckRX: -12
        })
      ],
      [
        1,
        pose({
          rootRX: 74,
          rootY: 0.05,
          rootZ: -0.88,
          armLFlex: 88,
          armRFlex: 88,
          armLAbduct: 12,
          armRAbduct: 12,
          elbowL: 6,
          elbowR: 6,
          hipL: 2,
          hipR: 2,
          kneeL: 3,
          kneeR: 3,
          ankleL: 26,
          ankleR: 26,
          neckRX: -18
        })
      ]
    ]
  },

  pullUp: {
    title: '引体向上',
    duration: 4,
    props: ['pullupBar'],
    camera: { yaw: 0.62, pitch: 0.06, radius: 4.25, target: [0, 1.35, 0] },
    gripAt: () => [0.44, 2.32, 0.1],
    muscles: { primary: ['back'], secondary: ['arm', 'shoulder'] },
    phases: [
      [0.55, '拉起'],
      [0.9, '顶峰'],
      [1.01, '下放']
    ],
    keys: [
      [
        0,
        pose({
          rootY: 0.26,
          armLFlex: 170,
          armRFlex: 170,
          armLAbduct: 16,
          armRAbduct: 16,
          elbowL: 8,
          elbowR: 8,
          hipL: 12,
          hipR: 12,
          kneeL: 34,
          kneeR: 34,
          spineRX: 2
        })
      ],
      [
        0.55,
        pose({
          rootY: 0.75,
          armLFlex: 158,
          armRFlex: 158,
          armLAbduct: 22,
          armRAbduct: 22,
          elbowL: 78,
          elbowR: 78,
          hipL: 20,
          hipR: 20,
          kneeL: 46,
          kneeR: 46,
          spineRX: 4
        })
      ],
      [
        1,
        pose({
          rootY: 0.26,
          armLFlex: 170,
          armRFlex: 170,
          armLAbduct: 16,
          armRAbduct: 16,
          elbowL: 8,
          elbowR: 8,
          hipL: 12,
          hipR: 12,
          kneeL: 34,
          kneeR: 34,
          spineRX: 2
        })
      ]
    ]
  },

  barbellRow: {
    title: '杠铃划船',
    duration: 3.4,
    props: ['barbell'],
    camera: { yaw: 1.12, pitch: 0.16, radius: 3.4, target: [0, 0.9, 0] },
    muscles: { primary: ['back'], secondary: ['arm', 'shoulder'] },
    phases: [
      [0.5, '拉起'],
      [0.85, '顶峰收缩'],
      [1.01, '下放']
    ],
    keys: [
      [
        0,
        pose({
          rootY: -0.06,
          hipL: 26,
          hipR: 26,
          kneeL: 26,
          kneeR: 26,
          spineRX: 48,
          chestRX: 6,
          neckRX: -28,
          armLFlex: 4,
          armRFlex: 4,
          elbowL: 10,
          elbowR: 10,
          armLAbduct: 7,
          armRAbduct: 7
        })
      ],
      [
        0.5,
        pose({
          rootY: -0.06,
          hipL: 26,
          hipR: 26,
          kneeL: 26,
          kneeR: 26,
          spineRX: 48,
          chestRX: 6,
          neckRX: -28,
          armLFlex: 16,
          armRFlex: 16,
          elbowL: 88,
          elbowR: 88,
          armLAbduct: 10,
          armRAbduct: 10
        })
      ],
      [
        1,
        pose({
          rootY: -0.06,
          hipL: 26,
          hipR: 26,
          kneeL: 26,
          kneeR: 26,
          spineRX: 48,
          chestRX: 6,
          neckRX: -28,
          armLFlex: 4,
          armRFlex: 4,
          elbowL: 10,
          elbowR: 10,
          armLAbduct: 7,
          armRAbduct: 7
        })
      ]
    ]
  },

  latPulldown: {
    title: '高位下拉',
    duration: 3.6,
    props: ['latBar'],
    camera: { yaw: 0.72, pitch: 0.16, radius: 4.0, target: [0, 1.02, 0] },
    gripAt(progress) {
      const pull = (1 - Math.cos(progress * Math.PI * 2)) / 2
      return [0.44, 1.57 - 0.49 * pull, 0.14 + 0.25 * pull]
    },
    muscles: { primary: ['back'], secondary: ['arm', 'shoulder'] },
    phases: [
      [0.5, '下拉'],
      [0.88, '顶峰收缩'],
      [1.01, '还原']
    ],
    keys: [
      [
        0,
        pose({
          rootY: -0.44,
          hipL: 84,
          hipR: 84,
          kneeL: 82,
          kneeR: 82,
          ankleL: 6,
          ankleR: 6,
          spineRX: 6,
          chestRX: 3,
          armLFlex: 166,
          armRFlex: 166,
          armLAbduct: 30,
          armRAbduct: 30,
          elbowL: 14,
          elbowR: 14
        })
      ],
      [
        0.5,
        pose({
          rootY: -0.44,
          hipL: 84,
          hipR: 84,
          kneeL: 82,
          kneeR: 82,
          ankleL: 6,
          ankleR: 6,
          spineRX: 10,
          chestRX: 5,
          armLFlex: 118,
          armRFlex: 118,
          armLAbduct: 26,
          armRAbduct: 26,
          elbowL: 104,
          elbowR: 104
        })
      ],
      [
        1,
        pose({
          rootY: -0.44,
          hipL: 84,
          hipR: 84,
          kneeL: 82,
          kneeR: 82,
          ankleL: 6,
          ankleR: 6,
          spineRX: 6,
          chestRX: 3,
          armLFlex: 166,
          armRFlex: 166,
          armLAbduct: 30,
          armRAbduct: 30,
          elbowL: 14,
          elbowR: 14
        })
      ]
    ]
  },

  deadlift: {
    title: '硬拉',
    duration: 4.2,
    props: ['barbell'],
    camera: { yaw: 1.02, pitch: 0.12, radius: 4, target: [0, 0.85, 0] },
    muscles: { primary: ['back', 'leg'], secondary: ['arm', 'core'] },
    phases: [
      [0.45, '起杠'],
      [0.8, '伸髋锁定'],
      [1.01, '下放']
    ],
    keys: [
      [
        0,
        pose({
          rootY: -0.15,
          rootZ: 0.04,
          hipL: 32,
          hipR: 32,
          kneeL: 44,
          kneeR: 44,
          spineRX: 42,
          chestRX: 8,
          neckRX: -30,
          armLFlex: 2,
          armRFlex: 2,
          elbowL: 8,
          elbowR: 8,
          armLAbduct: 18,
          armRAbduct: 18
        })
      ],
      [
        0.6,
        pose({
          rootY: 0,
          hipL: -6,
          hipR: -6,
          kneeL: 5,
          kneeR: 5,
          spineRX: 2,
          chestRX: -2,
          armLFlex: 4,
          armRFlex: 4,
          elbowL: 6,
          elbowR: 6,
          armLAbduct: 20,
          armRAbduct: 20
        })
      ],
      [
        1,
        pose({
          rootY: -0.15,
          rootZ: 0.04,
          hipL: 32,
          hipR: 32,
          kneeL: 44,
          kneeR: 44,
          spineRX: 42,
          chestRX: 8,
          neckRX: -30,
          armLFlex: 2,
          armRFlex: 2,
          elbowL: 8,
          elbowR: 8,
          armLAbduct: 18,
          armRAbduct: 18
        })
      ]
    ]
  },

  squat: {
    title: '深蹲',
    duration: 3.8,
    props: ['barbellBack'],
    camera: { yaw: 0.92, pitch: 0.14, radius: 3.6, target: [0, 0.95, 0] },
    muscles: { primary: ['leg'], secondary: ['core', 'back'] },
    phases: [
      [0.42, '下蹲'],
      [0.72, '底部停顿'],
      [0.95, '站起']
    ],
    keys: [
      [
        0,
        pose({
          armLFlex: -20,
          armRFlex: -20,
          armLAbduct: 20,
          armRAbduct: 20,
          armLRotate: 115,
          armRRotate: -115,
          elbowL: 125,
          elbowR: 125
        })
      ],
      [
        0.55,
        pose({
          rootY: -0.34,
          rootZ: 0.02,
          hipL: 82,
          hipR: 82,
          kneeL: 110,
          kneeR: 110,
          ankleL: 30,
          ankleR: 30,
          spineRX: 14,
          chestRX: 5,
          armLFlex: -20,
          armRFlex: -20,
          armLAbduct: 20,
          armRAbduct: 20,
          armLRotate: 115,
          armRRotate: -115,
          elbowL: 125,
          elbowR: 125
        })
      ],
      [
        1,
        pose({
          armLFlex: -20,
          armRFlex: -20,
          armLAbduct: 20,
          armRAbduct: 20,
          armLRotate: 115,
          armRRotate: -115,
          elbowL: 125,
          elbowR: 125
        })
      ]
    ]
  },

  legPress: {
    title: '腿举',
    duration: 3.4,
    props: ['pressSled'],
    camera: { yaw: 1.12, pitch: 0.16, radius: 4.2, target: [0, 0.62, 0.35] },
    muscles: { primary: ['leg'], secondary: ['core'] },
    phases: [
      [0.45, '蹬起'],
      [0.8, '锁膝前停'],
      [1.01, '下放']
    ],
    keys: [
      [
        0,
        pose({
          rootRX: 0,
          rootY: -0.5,
          rootZ: 0.1,
          hipL: 92,
          hipR: 92,
          kneeL: 96,
          kneeR: 96,
          ankleL: 4,
          ankleR: 4,
          armLFlex: 26,
          armRFlex: 26,
          armLAbduct: 26,
          armRAbduct: 26,
          elbowL: 72,
          elbowR: 72,
          neckRX: 4
        })
      ],
      [
        0.5,
        pose({
          rootRX: 0,
          rootY: -0.5,
          rootZ: 0.1,
          hipL: 88,
          hipR: 88,
          kneeL: 8,
          kneeR: 8,
          ankleL: 2,
          ankleR: 2,
          armLFlex: 26,
          armRFlex: 26,
          armLAbduct: 26,
          armRAbduct: 26,
          elbowL: 72,
          elbowR: 72,
          neckRX: 4
        })
      ],
      [
        1,
        pose({
          rootRX: 0,
          rootY: -0.5,
          rootZ: 0.1,
          hipL: 92,
          hipR: 92,
          kneeL: 96,
          kneeR: 96,
          ankleL: 4,
          ankleR: 4,
          armLFlex: 26,
          armRFlex: 26,
          armLAbduct: 26,
          armRAbduct: 26,
          elbowL: 72,
          elbowR: 72,
          neckRX: 4
        })
      ]
    ]
  },

  lunge: {
    title: '箭步蹲',
    duration: 4,
    props: ['dumbbells'],
    camera: { yaw: 1.22, pitch: 0.14, radius: 3.5, target: [0, 0.8, 0] },
    muscles: { primary: ['leg'], secondary: ['core'] },
    phases: [
      [0.45, '下蹲'],
      [0.7, '前腿发力'],
      [1.01, '站起']
    ],
    keys: [
      [
        0,
        pose({
          hipL: 6,
          hipR: -6,
          kneeL: 6,
          kneeR: 6,
          armLFlex: 4,
          armRFlex: 4,
          elbowL: 12,
          elbowR: 12,
          armLAbduct: 12,
          armRAbduct: 12
        })
      ],
      [
        0.5,
        pose({
          rootY: -0.28,
          rootZ: 0,
          hipL: 78,
          hipR: -30,
          kneeL: 98,
          kneeR: 100,
          ankleL: 10,
          ankleR: 30,
          spineRX: 12,
          armLFlex: 4,
          armRFlex: 4,
          elbowL: 12,
          elbowR: 12,
          armLAbduct: 12,
          armRAbduct: 12
        })
      ],
      [
        1,
        pose({
          hipL: 6,
          hipR: -6,
          kneeL: 6,
          kneeR: 6,
          armLFlex: 4,
          armRFlex: 4,
          elbowL: 12,
          elbowR: 12,
          armLAbduct: 12,
          armRAbduct: 12
        })
      ]
    ]
  },

  rdl: {
    title: '罗马尼亚硬拉',
    duration: 3.8,
    props: ['barbell'],
    camera: { yaw: 1.1, pitch: 0.12, radius: 3.7, target: [0, 0.8, 0] },
    muscles: { primary: ['leg', 'back'], secondary: ['core'] },
    phases: [
      [0.5, '髋部后移'],
      [0.82, '拉伸大腿后侧'],
      [1.01, '伸髋']
    ],
    keys: [
      [
        0,
        pose({
          hipL: -6,
          hipR: -6,
          kneeL: 8,
          kneeR: 8,
          spineRX: 2,
          armLFlex: 2,
          armRFlex: 2,
          elbowL: 8,
          elbowR: 8,
          armLAbduct: 18,
          armRAbduct: 18
        })
      ],
      [
        0.55,
        pose({
          rootY: -0.06,
          rootZ: 0.12,
          hipL: 58,
          hipR: 58,
          kneeL: 26,
          kneeR: 26,
          spineRX: 34,
          chestRX: 4,
          neckRX: -20,
          armLFlex: 4,
          armRFlex: 4,
          elbowL: 8,
          elbowR: 8,
          armLAbduct: 18,
          armRAbduct: 18
        })
      ],
      [
        1,
        pose({
          hipL: -6,
          hipR: -6,
          kneeL: 8,
          kneeR: 8,
          spineRX: 2,
          armLFlex: 2,
          armRFlex: 2,
          elbowL: 8,
          elbowR: 8,
          armLAbduct: 18,
          armRAbduct: 18
        })
      ]
    ]
  },

  overheadPress: {
    title: '站姿推举',
    duration: 3.4,
    props: ['barbell'],
    camera: { yaw: 0.86, pitch: 0.1, radius: 3.7, target: [0, 1.1, 0] },
    muscles: { primary: ['shoulder'], secondary: ['arm', 'core'] },
    phases: [
      [0.45, '推起'],
      [0.8, '锁肩'],
      [1.01, '下放']
    ],
    keys: [
      [
        0,
        pose({
          armLFlex: 12,
          armRFlex: 12,
          armLAbduct: 34,
          armRAbduct: 34,
          elbowL: 108,
          elbowR: 108,
          spineRX: 4
        })
      ],
      [
        0.5,
        pose({
          armLFlex: 168,
          armRFlex: 168,
          armLAbduct: 24,
          armRAbduct: 24,
          elbowL: 8,
          elbowR: 8,
          spineRX: 2
        })
      ],
      [
        1,
        pose({
          armLFlex: 12,
          armRFlex: 12,
          armLAbduct: 34,
          armRAbduct: 34,
          elbowL: 108,
          elbowR: 108,
          spineRX: 4
        })
      ]
    ]
  },

  lateralRaise: {
    title: '侧平举',
    duration: 3.2,
    props: ['dumbbells'],
    camera: { yaw: 0.55, pitch: 0.1, radius: 3.5, target: [0, 1.15, 0] },
    muscles: { primary: ['shoulder'], secondary: ['arm'] },
    phases: [
      [0.5, '抬起'],
      [0.72, '顶峰停顿'],
      [1.01, '下放']
    ],
    keys: [
      [
        0,
        pose({
          armLAbduct: 10,
          armRAbduct: 10,
          armLFlex: 2,
          armRFlex: 2,
          elbowL: 10,
          elbowR: 10
        })
      ],
      [
        0.5,
        pose({
          armLAbduct: 88,
          armRAbduct: 88,
          armLFlex: 6,
          armRFlex: 6,
          elbowL: 18,
          elbowR: 18
        })
      ],
      [
        1,
        pose({
          armLAbduct: 10,
          armRAbduct: 10,
          armLFlex: 2,
          armRFlex: 2,
          elbowL: 10,
          elbowR: 10
        })
      ]
    ]
  },

  facePull: {
    title: '面拉',
    duration: 3.4,
    props: ['cable', 'rope'],
    camera: { yaw: 0.86, pitch: 0.08, radius: 3.6, target: [0, 1.3, 0.3] },
    muscles: { primary: ['shoulder', 'back'], secondary: ['arm'] },
    phases: [
      [0.5, '拉向面部'],
      [0.8, '顶峰收缩'],
      [1.01, '还原']
    ],
    keys: [
      [
        0,
        pose({
          armLFlex: 72,
          armRFlex: 72,
          armLAbduct: 26,
          armRAbduct: 26,
          elbowL: 24,
          elbowR: 24,
          spineRX: 2
        })
      ],
      [
        0.5,
        pose({
          armLFlex: 56,
          armRFlex: 56,
          armLAbduct: 56,
          armRAbduct: 56,
          elbowL: 118,
          elbowR: 118,
          armLRotate: 26,
          armRRotate: -26,
          spineRX: 4
        })
      ],
      [
        1,
        pose({
          armLFlex: 72,
          armRFlex: 72,
          armLAbduct: 26,
          armRAbduct: 26,
          elbowL: 24,
          elbowR: 24,
          spineRX: 2
        })
      ]
    ]
  },

  curl: {
    title: '哑铃弯举',
    duration: 2.8,
    props: ['dumbbells'],
    camera: { yaw: 0.78, pitch: 0.1, radius: 3.2, target: [0, 1.05, 0] },
    muscles: { primary: ['arm'], secondary: ['shoulder'] },
    phases: [
      [0.5, '弯举'],
      [0.78, '顶峰收缩'],
      [1.01, '下放']
    ],
    keys: [
      [
        0,
        pose({ armLFlex: 6, armRFlex: 6, elbowL: 12, elbowR: 12, armLAbduct: 12, armRAbduct: 12 })
      ],
      [
        0.5,
        pose({ armLFlex: 10, armRFlex: 10, elbowL: 138, elbowR: 138, armLAbduct: 14, armRAbduct: 14 })
      ],
      [
        1,
        pose({ armLFlex: 6, armRFlex: 6, elbowL: 12, elbowR: 12, armLAbduct: 12, armRAbduct: 12 })
      ]
    ]
  },

  pushdown: {
    title: '绳索臂屈伸',
    duration: 2.8,
    props: ['cable', 'rope'],
    camera: { yaw: 0.8, pitch: 0.08, radius: 3.4, target: [0, 1.15, 0.3] },
    muscles: { primary: ['arm'], secondary: ['core'] },
    phases: [
      [0.5, '下压'],
      [0.78, '伸直锁肘'],
      [1.01, '还原']
    ],
    keys: [
      [
        0,
        pose({
          armLFlex: 4,
          armRFlex: 4,
          armLAbduct: 10,
          armRAbduct: 10,
          elbowL: 86,
          elbowR: 86,
          spineRX: 4
        })
      ],
      [
        0.5,
        pose({
          armLFlex: 4,
          armRFlex: 4,
          armLAbduct: 10,
          armRAbduct: 10,
          elbowL: 8,
          elbowR: 8,
          spineRX: 6
        })
      ],
      [
        1,
        pose({
          armLFlex: 4,
          armRFlex: 4,
          armLAbduct: 10,
          armRAbduct: 10,
          elbowL: 86,
          elbowR: 86,
          spineRX: 4
        })
      ]
    ]
  },

  plank: {
    title: '平板支撑',
    duration: 5,
    props: [],
    camera: { yaw: 1.3, pitch: 0.2, radius: 3.4, target: [0, 0.45, 0] },
    muscles: { primary: ['core'], secondary: ['shoulder', 'leg'] },
    phases: [
      [0.5, '保持'],
      [1.01, '稳定呼吸']
    ],
    keys: [
      [
        0,
        pose({
          rootRX: 74,
          rootY: 0.05,
          rootZ: -0.88,
          armLFlex: 88,
          armRFlex: 88,
          armLAbduct: 12,
          armRAbduct: 12,
          elbowL: 5,
          elbowR: 5,
          hipL: 2,
          hipR: 2,
          kneeL: 2,
          kneeR: 2,
          ankleL: 26,
          ankleR: 26,
          neckRX: -20
        })
      ],
      [
        0.5,
        pose({
          rootRX: 73,
          rootY: 0.06,
          rootZ: -0.88,
          armLFlex: 88,
          armRFlex: 88,
          armLAbduct: 12,
          armRAbduct: 12,
          elbowL: 6,
          elbowR: 6,
          hipL: 3,
          hipR: 3,
          kneeL: 2,
          kneeR: 2,
          ankleL: 26,
          ankleR: 26,
          neckRX: -20
        })
      ],
      [
        1,
        pose({
          rootRX: 74,
          rootY: 0.05,
          rootZ: -0.88,
          armLFlex: 88,
          armRFlex: 88,
          armLAbduct: 12,
          armRAbduct: 12,
          elbowL: 5,
          elbowR: 5,
          hipL: 2,
          hipR: 2,
          kneeL: 2,
          kneeR: 2,
          ankleL: 26,
          ankleR: 26,
          neckRX: -20
        })
      ]
    ]
  },

  crunch: {
    title: '卷腹',
    duration: 3,
    props: [],
    camera: { yaw: 1.1, pitch: 0.2, radius: 3.2, target: [0, 0.35, 0] },
    muscles: { primary: ['core'], secondary: [] },
    phases: [
      [0.5, '卷起'],
      [0.78, '顶峰'],
      [1.01, '下放']
    ],
    keys: [
      [
        0,
        pose({
          rootRX: -90,
          rootY: 0.14,
          rootZ: 0.9,
          hipL: 52,
          hipR: 52,
          kneeL: 88,
          kneeR: 88,
          armLFlex: 146,
          armRFlex: 146,
          armLAbduct: 42,
          armRAbduct: 42,
          elbowL: 118,
          elbowR: 118,
          neckRX: 6
        })
      ],
      [
        0.5,
        pose({
          rootRX: -90,
          rootY: 0.14,
          rootZ: 0.9,
          hipL: 58,
          hipR: 58,
          kneeL: 92,
          kneeR: 92,
          spineRX: 26,
          chestRX: 10,
          armLFlex: 146,
          armRFlex: 146,
          armLAbduct: 42,
          armRAbduct: 42,
          elbowL: 118,
          elbowR: 118,
          neckRX: 14
        })
      ],
      [
        1,
        pose({
          rootRX: -90,
          rootY: 0.14,
          rootZ: 0.9,
          hipL: 52,
          hipR: 52,
          kneeL: 88,
          kneeR: 88,
          armLFlex: 146,
          armRFlex: 146,
          armLAbduct: 42,
          armRAbduct: 42,
          elbowL: 118,
          elbowR: 118,
          neckRX: 6
        })
      ]
    ]
  },

  jog: {
    title: '跑步机慢跑',
    duration: 1.3,
    props: ['treadmill'],
    groundHeight: 0.15,
    camera: { yaw: 1.23, pitch: 0.12, radius: 3.9, target: [0, 1.0, 0.1] },
    muscles: { primary: ['leg'], secondary: ['core', 'arm'] },
    phases: [
      [0.25, '左腿支撑'],
      [0.5, '腾空'],
      [0.75, '右腿支撑'],
      [1.01, '腾空']
    ],
    keys: [
      [
        0,
        pose({
          rootY: 0.02,
          spineRX: 8,
          hipL: 38,
          kneeL: 66,
          hipR: -24,
          kneeR: 42,
          armLFlex: -38,
          armRFlex: 42,
          elbowL: 84,
          elbowR: 84
        })
      ],
      [
        0.25,
        pose({
          rootY: 0.07,
          spineRX: 8,
          hipL: 6,
          kneeL: 18,
          hipR: 46,
          kneeR: 96,
          armLFlex: 6,
          armRFlex: 12,
          elbowL: 84,
          elbowR: 84
        })
      ],
      [
        0.5,
        pose({
          rootY: 0.02,
          spineRX: 8,
          hipL: -24,
          kneeL: 42,
          hipR: 38,
          kneeR: 66,
          armLFlex: 42,
          armRFlex: -38,
          elbowL: 84,
          elbowR: 84
        })
      ],
      [
        0.75,
        pose({
          rootY: 0.07,
          spineRX: 8,
          hipL: 46,
          kneeL: 96,
          hipR: 6,
          kneeR: 18,
          armLFlex: 12,
          armRFlex: 6,
          elbowL: 84,
          elbowR: 84
        })
      ],
      [
        1,
        pose({
          rootY: 0.02,
          spineRX: 8,
          hipL: 38,
          kneeL: 66,
          hipR: -24,
          kneeR: 42,
          armLFlex: -38,
          armRFlex: 42,
          elbowL: 84,
          elbowR: 84
        })
      ]
    ]
  },

  jumpRope: {
    title: '跳绳',
    duration: 1.05,
    props: ['jumpRope'],
    camera: { yaw: 0.7, pitch: 0.12, radius: 3.6, target: [0, 1.0, 0] },
    muscles: { primary: ['leg'], secondary: ['core', 'arm'] },
    phases: [
      [0.4, '起跳'],
      [0.7, '落地缓冲'],
      [1.01, '起跳']
    ],
    keys: [
      [
        0,
        pose({
          rootY: 0.04,
          hipL: 14,
          hipR: 14,
          kneeL: 18,
          kneeR: 18,
          ankleL: 16,
          ankleR: 16,
          armLFlex: 20,
          armRFlex: 20,
          armLAbduct: 26,
          armRAbduct: 26,
          elbowL: 58,
          elbowR: 58
        })
      ],
      [
        0.35,
        pose({
          rootY: 0.14,
          hipL: 4,
          hipR: 4,
          kneeL: 8,
          kneeR: 8,
          ankleL: 30,
          ankleR: 30,
          armLFlex: 16,
          armRFlex: 16,
          armLAbduct: 24,
          armRAbduct: 24,
          elbowL: 52,
          elbowR: 52
        })
      ],
      [
        0.65,
        pose({
          rootY: 0.02,
          hipL: 22,
          hipR: 22,
          kneeL: 34,
          kneeR: 34,
          ankleL: 8,
          ankleR: 8,
          armLFlex: 22,
          armRFlex: 22,
          armLAbduct: 26,
          armRAbduct: 26,
          elbowL: 60,
          elbowR: 60
        })
      ],
      [
        1,
        pose({
          rootY: 0.04,
          hipL: 14,
          hipR: 14,
          kneeL: 18,
          kneeR: 18,
          ankleL: 16,
          ankleR: 16,
          armLFlex: 20,
          armRFlex: 20,
          armLAbduct: 26,
          armRAbduct: 26,
          elbowL: 58,
          elbowR: 58
        })
      ]
    ]
  }
}

// 站立类动作让脚掌每帧贴地；引体向上把身体对齐到固定的横杆
for (const id of [
  'squat',
  'deadlift',
  'rdl',
  'barbellRow',
  'curl',
  'lateralRaise',
  'overheadPress',
  'facePull',
  'pushdown',
  'lunge',
  'jog'
]) {
  ANIMATIONS[id].ground = 'feet'
}

/** 动作名 → 动画，后台新增的动作按名字关键词与肌群兜底 */
const NAME_ALIASES = [
  [['卧推', 'bench'], 'benchPress'],
  [['飞鸟'], 'dumbbellFly'],
  [['上斜'], 'inclinePress'],
  [['俯卧撑'], 'pushUp'],
  [['引体'], 'pullUp'],
  [['划船'], 'barbellRow'],
  [['下拉'], 'latPulldown'],
  [['罗马尼亚'], 'rdl'],
  [['硬拉'], 'deadlift'],
  [['深蹲'], 'squat'],
  [['腿举'], 'legPress'],
  [['箭步', '弓步'], 'lunge'],
  [['推举', '肩推'], 'overheadPress'],
  [['侧平举'], 'lateralRaise'],
  [['面拉'], 'facePull'],
  [['弯举'], 'curl'],
  [['臂屈伸', '下压'], 'pushdown'],
  [['平板支撑'], 'plank'],
  [['卷腹'], 'crunch'],
  [['跳绳'], 'jumpRope'],
  [['跑', '走'], 'jog']
]

const GROUP_FALLBACK = {
  CHEST: 'pushUp',
  BACK: 'barbellRow',
  LEG: 'squat',
  SHOULDER: 'lateralRaise',
  ARM: 'curl',
  CORE: 'plank',
  CARDIO: 'jog'
}

export function resolveAnimation(name = '', muscleGroup = 'CHEST') {
  const text = String(name)
  for (const [keywords, id] of NAME_ALIASES) {
    if (keywords.some((k) => text.includes(k))) return { id, ...ANIMATIONS[id] }
  }
  const id = GROUP_FALLBACK[muscleGroup] || 'squat'
  return { id, ...ANIMATIONS[id] }
}

/** 单次往返内按进度取插值姿态 */
export function samplePose(anim, t) {
  const keys = anim.keys
  let index = 0
  while (index < keys.length - 1 && t > keys[index + 1][0]) index += 1
  const [t0, p0] = keys[index]
  const [t1, p1] = keys[Math.min(index + 1, keys.length - 1)]
  const span = Math.max(t1 - t0, 1e-5)
  let k = Math.min(Math.max((t - t0) / span, 0), 1)
  // 缓入缓出，动作在两端有停顿感
  k = k * k * (3 - 2 * k)
  const out = {}
  for (const key of Object.keys(BASE_POSE)) {
    const a = p0[key] ?? BASE_POSE[key]
    const b = p1[key] ?? BASE_POSE[key]
    out[key] = a + (b - a) * k
  }
  return out
}

/** 当前所处阶段文案 */
export function phaseLabel(anim, t) {
  for (const [at, label] of anim.phases) {
    if (t <= at) return label
  }
  return anim.phases[anim.phases.length - 1][1]
}
