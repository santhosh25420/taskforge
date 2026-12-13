#!/usr/bin/env python3
"""Exercise organisation, project and task CRUD against a running TaskForge API."""

import argparse
import json
import sys
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen
from uuid import UUID, uuid4


def run(base_url, owner_id):
    def request(method, path, expected, body=None):
        data = json.dumps(body).encode() if body is not None else None
        req = Request(base_url.rstrip("/") + path, method=method, data=data,
                      headers={"Content-Type": "application/json", "Accept": "application/json"})
        try:
            response = urlopen(req, timeout=10)
        except HTTPError as exc:
            response = exc
        with response:
            status = response.status
            raw = response.read()
        print(f"{method:6} {path} -> {status}", flush=True)
        if status not in expected:
            detail = raw.decode(errors="replace")[:500]
            raise ValueError(f"{method} {path}: expected HTTP {expected}, got {status}. {detail}")
        return status, json.loads(raw) if raw else None

    if owner_id is None:
        email = "taskforge-api-test@example.invalid"
        lookup = "/users/mail?" + urlencode({"email": email})
        status, user = request("GET", lookup, (200, 404))
        if status == 404:
            # A concurrent run may have just created the same reusable owner.
            request("POST", "/users", (200, 409), {"name": "API Test Owner", "email": email})
            _, user = request("GET", lookup, (200,))
        owner_id = UUID(user["id"])

    remaining = []

    def check_fields(path, actual, expected):
        for field, value in expected.items():
            if not isinstance(actual, dict) or field not in actual or actual[field] != value:
                raise ValueError(f"{path}: expected field {field!r} to equal {value!r}")

    def exercise(collection, create_body, update_body, created_status, list_query="", defaults=None):
        _, created = request("POST", collection, (created_status,), create_body)
        resource_id = str(UUID(created["id"]))
        path = f"{collection}/{resource_id}"
        remaining.append(path)
        check_fields(path, created, {**create_body, **(defaults or {})})

        _, items = request("GET", collection + list_query, (200,))
        if not isinstance(items, list) or not any(item["id"] == resource_id for item in items):
            raise ValueError(f"{collection}{list_query}: missing newly created ID {resource_id}")

        _, updated = request("PUT", path, (200,), update_body)
        expected = {**create_body, **update_body, "id": resource_id}
        check_fields(path, updated, expected)
        _, stored = request("GET", path, (200,))
        check_fields(path, stored, expected)
        return resource_id

    try:
        name = f"API test {uuid4()}"
        org = exercise("/organisation", {"name": name, "ownerId": str(owner_id)},
                       {"name": name + " updated"}, 200)
        project = exercise("/projects", {"title": "Website", "organisationId": org},
                           {"title": "Website updated", "organisationId": org}, 201,
                           "?organisationId=" + org)
        exercise("/tasks", {"title": "Draft", "projectId": project},
                 {"title": "Review", "projectId": project, "description": "Review copy", "status": "DONE"},
                 201, "?projectId=" + project, defaults={"status": "TODO"})

        request("DELETE", "/organisation/" + org, (409,))
        request("DELETE", "/projects/" + project, (409,))
        while remaining:
            path = remaining[-1]
            request("DELETE", path, (204,))
            remaining.pop()
            request("GET", path, (404,))
    finally:
        for path in reversed(remaining):
            try:
                request("DELETE", path, (204, 404))
            except (OSError, ValueError) as exc:
                print(f"Cleanup failed for {path}: {exc}", file=sys.stderr)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-url", default="http://127.0.0.1:8081/taskforge",
                        help="API URL including /taskforge (default: %(default)s)")
    parser.add_argument("--owner-id", type=UUID,
                        help="existing owner UUID; otherwise reuse or create the API Test Owner")
    args = parser.parse_args()
    try:
        run(args.base_url, args.owner_id)
    except (OSError, URLError, ValueError, KeyError, TypeError) as error:
        sys.exit(f"FAIL: {error}")
    print("PASS: organisation, project and task CRUD")
