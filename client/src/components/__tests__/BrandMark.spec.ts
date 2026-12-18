import { mount } from '@vue/test-utils'
import { expect, it } from 'vitest'
import BrandWordmark from '../BrandWordmark.vue'
it('pairs the Leafbound name with the installed app icon', () => {
  const logo = mount(BrandWordmark)
  expect(logo.text()).toBe('Leafbound')
  expect(logo.get('img').attributes()).toMatchObject({ src: expect.stringMatching(/svg/), alt: '' })
})
