import { test } from 'node:test'
import assert from 'node:assert/strict'
import { passwordChangeError, passwordChangeIssue, passwordPattern } from '../src/utils/password.js'

test('管理员重置无需原密码，仍校验新密码和确认密码，自助修改仍需原密码', () => {
  const form = { currentPassword: '', newPassword: 'short', confirm: '' }
  assert.equal(passwordChangeIssue(form, true).field, 'newPassword')
  form.newPassword = ' New12345 '
  form.confirm = 'New12345'
  assert.equal(passwordChangeIssue(form, true).field, 'confirm')
  form.confirm = form.newPassword
  assert.equal(passwordChangeIssue(form, true), null)
  assert.equal(passwordChangeIssue(form).field, 'currentPassword')
})

test('注册和改密使用相同的长度边界、英文字母和数字规则', () => {
  for (const value of ['abc12345', 'a'.repeat(63) + '1', '  Abc123"  ']) assert.ok(passwordPattern.test(value))
  for (const value of ['abc1234', 'a'.repeat(64) + '1', '12345678', 'abcdefgh', 'abc12345\u0085']) assert.ok(!passwordPattern.test(value))
})

test('改密按输入顺序定位错误，粘贴超长密码不得截断后提交', () => {
  const form = { currentPassword: '', newPassword: '', confirm: '' }
  assert.equal(passwordChangeIssue(form).field, 'currentPassword')
  form.currentPassword = 'old'
  form.newPassword = form.confirm = 'a'.repeat(64) + '1'
  assert.equal(passwordChangeIssue(form).field, 'newPassword')
  form.newPassword = 'a'.repeat(63) + '1'
  assert.equal(passwordChangeIssue(form).field, 'confirm')
  form.confirm = form.newPassword
  assert.equal(passwordChangeIssue(form), null)
})

test('改密要求当前密码、不同的新密码、两次精确一致，保留空格', () => {
  const valid = { currentPassword: 'Old12345', newPassword: ' New12345 ', confirm: ' New12345 ' }
  assert.equal(passwordChangeError(valid), '')
  for (const invalid of [{ currentPassword: ' ' }, { currentPassword: valid.newPassword },
    { newPassword: 'short', confirm: 'short' }, { confirm: '' }, { confirm: 'New12345' }]) {
    assert.ok(passwordChangeError({ ...valid, ...invalid }))
  }
})
