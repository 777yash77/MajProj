import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'auth_provider.dart';
import '../../core/widgets.dart';

class LoginScreen extends ConsumerStatefulWidget {
  const LoginScreen({super.key});
  @override
  ConsumerState<LoginScreen> createState() => _Login();
}

class _Login extends ConsumerState<LoginScreen> {
  final email = TextEditingController(), password = TextEditingController();
  bool create = false, adult = false;
  String name = '', error = '';
  @override
  void dispose() {
    email.dispose();
    password.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final busy = ref.watch(authProvider.select((a) => a.isLoading));
    return Scaffold(
        body: SafeArea(
            child: ListView(padding: const EdgeInsets.all(18), children: [
      ClipRRect(
          borderRadius: BorderRadius.circular(14),
          child: Stack(
            alignment: Alignment.bottomLeft,
            children: [
              Image.asset('assets/football760.webp',
                  cacheWidth: 720,
                  width: double.infinity,
                  fit: BoxFit.cover,
                  height: 172),
              Container(
                height: 172,
                decoration: const BoxDecoration(
                  gradient: LinearGradient(
                    begin: Alignment.topCenter,
                    end: Alignment.bottomCenter,
                    colors: [Color(0x220f0f0f), Color(0xd60f0f0f)],
                  ),
                ),
              ),
              const Padding(
                padding: EdgeInsets.all(14),
                child: PlayGridLogo(size: 36, onDark: true),
              ),
            ],
          )),
      const SizedBox(height: 16),
      Panel([
        TitleText(create ? 'Join PlayGrid' : 'Welcome back'),
        const Text('Coimbatore · Adult sports pilot'),
        if (create) Field('Display name', name, (s) => name = s),
        TextField(
            controller: email,
            keyboardType: TextInputType.emailAddress,
            autofillHints: const [AutofillHints.email],
            decoration: const InputDecoration(labelText: 'Email')),
        TextField(
            controller: password,
            obscureText: true,
            decoration: const InputDecoration(labelText: 'Password')),
        if (create)
          CheckboxListTile(
              value: adult,
              onChanged: (v) => setState(() => adult = v!),
              title: const Text('I am 18 or older')),
        if (error.isNotEmpty)
          Text(error,
              style: TextStyle(color: Theme.of(context).colorScheme.error)),
        FilledButton(
            onPressed: busy || (create && !adult)
                ? null
                : () async {
                    try {
                      await ref.read(authProvider.notifier).login(
                          email.text, password.text,
                          name: create ? name : null);
                    } catch (e) {
                      if (mounted) setState(() => error = errorText(e));
                    }
                  },
            child: Text(busy
                ? 'Please wait…'
                : create
                    ? 'Register'
                    : 'Sign in')),
        TextButton(
            onPressed: () => setState(() => create = !create),
            child: Text(
                create ? 'Already registered? Sign in' : 'Create an account'))
      ]),
      if (!create)
        Wrap(
            spacing: 6,
            children: ['captain.a', 'owner.cbe', 'solo']
                .map((n) => OutlinedButton(
                    onPressed: () => email.text = '$n@playgrid.local',
                    child: Text('Demo · $n')))
                .toList())
    ])));
  }
}
