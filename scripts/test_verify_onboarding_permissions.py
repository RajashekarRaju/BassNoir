import importlib.util
from pathlib import Path
import unittest

SPEC = importlib.util.spec_from_file_location("permissions", Path(__file__).with_name("verify-onboarding-permissions.py"))
MODULE = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(MODULE)


class PermissionPreparationTest(unittest.TestCase):
    def test_scopes_to_primary_user_and_preserves_explicit_choice_flags(self):
        dump = """    User 0: installed=true
      runtime permissions:
        android.permission.POST_NOTIFICATIONS: granted=false, flags=[ USER_SET|USER_FIXED|USER_SENSITIVE_WHEN_DENIED]
    User 10: installed=true
      runtime permissions:
        android.permission.POST_NOTIFICATIONS: granted=true, flags=[]
Queries:
"""
        self.assertEqual({"granted": False, "flags": ["USER_FIXED", "USER_SET"]}, MODULE.permission_state(dump))

    def test_grant_without_user_choice_is_not_changed_into_explicit_user_choice(self):
        dump = "    User 0: installed=true\n        android.permission.POST_NOTIFICATIONS: granted=true, flags=[]\nQueries:"
        self.assertEqual({"granted": True, "flags": []}, MODULE.permission_state(dump))

    def test_missing_declaration_and_policy_control_are_rejected_before_mutation(self):
        for dump in (
            "    User 0: installed=true\nQueries:",
            "    User 0: installed=true\nandroid.permission.POST_NOTIFICATIONS: granted=false, flags=[POLICY_FIXED]",
            "    User 0: installed=true\nandroid.permission.POST_NOTIFICATIONS: granted=true, flags=[SYSTEM_FIXED]",
        ):
            with self.assertRaises(ValueError):
                MODULE.permission_state(dump)


if __name__ == "__main__":
    unittest.main()
