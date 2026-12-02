(ns agorgl.cli-test
  (:require
   [clojure.test :refer [deftest is testing]]
   [agorgl.cli :as sut])) ; system under test

(deftest a-test
  (testing "passes sample test"
    (is (= 4 (+ 2 2)))))
