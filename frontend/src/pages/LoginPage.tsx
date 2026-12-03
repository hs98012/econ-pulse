import { useMutation } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router'
import { FormField } from '@/components/FormField'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { errorMessage } from '@/lib/api/error-message'
import { useAuth } from '@/lib/auth/use-auth'
import { safeRedirectPath } from '@/lib/utils'

export function LoginPage() {
  const { login, user } = useAuth()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const redirectParam = searchParams.get('redirect')
  const redirectTo = safeRedirectPath(redirectParam)
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')

  const mutation = useMutation({
    mutationFn: () => login({ email: email.trim(), password }),
    onSuccess: () => navigate(redirectTo, { replace: true }),
  })

  if (user && !mutation.isSuccess) {
    return <Navigate to={redirectTo} replace />
  }

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    if (!email.trim() || !password) return
    mutation.mutate()
  }

  const signupLink = redirectParam ? `/signup?redirect=${encodeURIComponent(redirectTo)}` : '/signup'

  return (
    <div className="mx-auto max-w-sm pt-8">
      <h1 className="text-[28px] font-bold text-grey-900">로그인</h1>
      {redirectParam && <p className="mt-2 text-grey-600">로그인하면 보던 화면으로 돌아가요.</p>}
      <form onSubmit={handleSubmit} className="mt-8 space-y-5" noValidate>
        <FormField label="이메일" htmlFor="login-email">
          <Input
            id="login-email"
            type="email"
            autoComplete="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            required
          />
        </FormField>
        <FormField label="비밀번호" htmlFor="login-password">
          <Input
            id="login-password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            required
          />
        </FormField>
        {mutation.isError && (
          <p role="alert" className="text-sm font-medium text-grey-900">
            {errorMessage(mutation.error)}
          </p>
        )}
        <Button type="submit" size="lg" className="w-full" disabled={mutation.isPending || !email.trim() || !password}>
          {mutation.isPending ? '로그인 중' : '로그인'}
        </Button>
      </form>
      <p className="mt-6 text-center text-[15px] text-grey-600">
        아직 회원이 아니신가요?{' '}
        <Link to={signupLink} className="font-semibold text-primary hover:underline">
          회원가입
        </Link>
      </p>
    </div>
  )
}
